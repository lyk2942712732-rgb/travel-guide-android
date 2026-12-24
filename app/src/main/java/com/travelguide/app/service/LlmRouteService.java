package com.travelguide.app.service;

import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.RoutePlan;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Supports both OpenAI Chat Completions (/v1/chat/completions) and Anthropic Messages (/v1/messages)
 * protocols for live model listing, connection testing, and intelligent travel route generation.
 * Automatically degrades to LocalRouteGenerator if API key is empty, unreachable, or invalid.
 */
public class LlmRouteService {

    public static final String PROTOCOL_OPENAI = "openai";
    public static final String PROTOCOL_ANTHROPIC = "anthropic";
    public static final String ANTHROPIC_VERSION = "2023-06-01";

    public static class LlmConfig {
        public String baseUrl;
        public String apiKey;
        public String model;
        public String protocol = PROTOCOL_OPENAI;

        public boolean isAnthropic() {
            return PROTOCOL_ANTHROPIC.equalsIgnoreCase(protocol);
        }
    }

    public static class ModelListResult {
        public boolean success;
        public List<String> models = new ArrayList<>();
        public String message;
    }

    public static RoutePlan generateRouteWithFallback(List<MapMarker> orderedMarkers,
                                                      LocalRouteGenerator.RoutePreference pref,
                                                      LlmConfig config,
                                                      String amapKey) {
        if (config == null || config.apiKey == null || config.apiKey.trim().isEmpty()) {
            return LocalRouteGenerator.generate(
                    orderedMarkers, pref,
                    "未配置大模型 API Key，已自动启用本地智能规则引擎生成路线（点击右上角“接口配置”可接入 OpenAI/Anthropic 协议大模型）",
                    amapKey, true);
        }

        try {
            RoutePlan aiPlan = requestLlm(orderedMarkers, pref, config);
            if (aiPlan != null && !aiPlan.stops.isEmpty()) {
                return aiPlan;
            }
            return LocalRouteGenerator.generate(
                    orderedMarkers, pref,
                    "大模型返回格式解析异常，已自动降级为本地智能规则引擎生成路线",
                    amapKey, true);
        } catch (Exception e) {
            String err = e.getMessage() == null ? "网络连接失败" : e.getMessage();
            if (err.length() > 70) err = err.substring(0, 70) + "...";
            return LocalRouteGenerator.generate(
                    orderedMarkers, pref,
                    "大模型API暂不可用（" + err + "），已自动启用本地规则路线生成保障演示",
                    amapKey, true);
        }
    }

    /**
     * Fetches live available model IDs from the configured endpoint.
     * Supports OpenAI (/v1/models), Anthropic (/v1/models with x-api-key), and automatic fallback
     * for gateways like DeepSeek where Anthropic messages live under /anthropic/v1/messages while
     * models live under /v1/models.
     */
    public static ModelListResult fetchAvailableModels(LlmConfig config) {
        ModelListResult res = new ModelListResult();
        if (config == null || config.apiKey == null || config.apiKey.trim().isEmpty()) {
            res.success = false;
            res.message = "请先填写 API Key 再获取模型列表";
            return res;
        }
        String key = config.apiKey.trim();
        boolean isAnthropic = config.isAnthropic();
        List<ModelProbe> probes = buildModelProbes(config.baseUrl, isAnthropic);

        Exception lastErr = null;
        for (ModelProbe probe : probes) {
            try {
                Map<String, String> headers = buildAuthHeaders(key, probe.useAnthropicHeaders);
                String resp = sendHttp("GET", probe.url, headers, null, 10000, 15000);
                List<String> parsed = parseModelIds(resp);
                if (!parsed.isEmpty()) {
                    res.models.addAll(parsed);
                    res.success = true;
                    res.message = "已从接口获取 " + parsed.size() + " 个可用模型";
                    return res;
                }
            } catch (Exception e) {
                lastErr = e;
                // Stop immediately on 401/403 auth errors (wrong key for this provider)
                String m = e.getMessage() == null ? "" : e.getMessage();
                if (m.contains("HTTP 401") || m.contains("HTTP 403")) {
                    break;
                }
            }
        }

        res.success = false;
        String err = lastErr == null || lastErr.getMessage() == null ? "" : lastErr.getMessage();
        if (err.contains("HTTP 401") || err.contains("HTTP 403")) {
            res.message = "API Key 无效或与当前服务商不匹配（HTTP 401），请填入对应平台的 Key";
        } else if (err.contains("HTTP 404")) {
            res.message = "该服务商暂未开放 /models 列表接口（HTTP 404），可手动输入模型名";
        } else if (err.isEmpty()) {
            res.message = "接口未返回可用模型列表，可手动输入模型名称";
        } else {
            if (err.length() > 56) err = err.substring(0, 56) + "...";
            res.message = "获取模型列表失败（" + err + "）";
        }
        return res;
    }

    public static String testConnection(LlmConfig config) {
        if (config == null || config.apiKey == null || config.apiKey.trim().isEmpty()) {
            return "请先填写 API Key";
        }
        String key = config.apiKey.trim();
        String model = (config.model == null || config.model.trim().isEmpty())
                ? "deepseek-flash" : config.model.trim();
        boolean isAnthropic = config.isAnthropic();
        String endpoint = normalizeChatEndpoint(config.baseUrl, config.protocol);

        try {
            if (isAnthropic) {
                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("max_tokens", 32);
                body.put("system", "Reply concisely.");
                JSONArray msgs = new JSONArray();
                JSONObject m = new JSONObject();
                m.put("role", "user");
                m.put("content", "请仅回复OK两个字");
                msgs.put(m);
                body.put("messages", msgs);

                String resp = sendHttp("POST", endpoint, buildAuthHeaders(key, true),
                        body.toString(), 15000, 35000);
                String text = extractAnthropicContent(new JSONObject(resp));
                if (!text.isEmpty()) {
                    return "连接成功！Anthropic 协议响应正常（模型：" + model + "）";
                }
                return "Anthropic 接口已响应，但未返回文本内容";
            } else {
                JSONObject body = new JSONObject();
                body.put("model", model);
                JSONArray msgs = new JSONArray();
                JSONObject m = new JSONObject();
                m.put("role", "user");
                m.put("content", "请仅回复OK两个字");
                msgs.put(m);
                body.put("messages", msgs);
                body.put("max_tokens", 32);

                String resp = sendHttp("POST", endpoint, buildAuthHeaders(key, false),
                        body.toString(), 15000, 35000);
                JSONObject json = new JSONObject(resp);
                JSONArray choices = json.optJSONArray("choices");
                if (choices != null && choices.length() > 0) {
                    return "连接成功！OpenAI 协议响应正常（模型：" + model + "）";
                }
                return "接口已响应，但未返回标准 choices 字段";
            }
        } catch (Exception e) {
            String err = e.getMessage() == null ? "网络异常" : e.getMessage();
            if (err.contains("HTTP 401") || err.contains("HTTP 403")) {
                return "连接失败：API Key 无效或与当前服务商不匹配（HTTP 401）";
            }
            if (err.length() > 90) err = err.substring(0, 90) + "...";
            return "连接失败：" + err;
        }
    }

    private static RoutePlan requestLlm(List<MapMarker> orderedMarkers,
                                        LocalRouteGenerator.RoutePreference pref,
                                        LlmConfig config) throws Exception {
        StringBuilder markersText = new StringBuilder();
        for (int i = 0; i < orderedMarkers.size(); i++) {
            MapMarker m = orderedMarkers.get(i);
            markersText.append(i + 1).append(". ")
                    .append(m.name)
                    .append("（类型:").append(m.category)
                    .append("，坐标:").append(String.format(Locale.US, "%.5f,%.5f", m.latitude, m.longitude));
            if (m.remark != null && !m.remark.isEmpty()) {
                markersText.append("，备注:").append(m.remark);
            }
            markersText.append("）\n");
        }

        String systemPrompt = "你是一位资深中国城市旅游规划师。请严格按照用户给定的点位顺序与出行偏好，"
                + "输出连贯、实用、时间合理的旅游路线方案。必须严格保留全部 " + orderedMarkers.size()
                + " 个点位，stops 数组长度必须严格等于 " + orderedMarkers.size()
                + "，严禁遗漏、跳过、合并或新增任何点位。第1站的 transitFromPrev 请直接写出发交通建议，不要以破折号开头。"
                + "如提供了目的地实时天气与预报，请务必在站点建议与出行贴士中结合真实气温、风雨或日落能见度给出实用穿衣、雨具或室内外调节建议。"
                + "如提供了高德多交通方式实时数据（公交地铁、打车/驾车、骑行、步行），请结合用户出行偏好与各段距离，为每一段在 transitFromPrev 中给出最合理的一套具体交通方案（包含真实线路/站名、实测耗时与预估费用）。"
                + "你必须仅返回合法 JSON，不要包含 Markdown 代码块或多余解释。"
                + "JSON 结构必须为：\n"
                + "{\n"
                + "  \"title\": \"路线标题\",\n"
                + "  \"summary\": \"整体路线亮点与连贯性概述\",\n"
                + "  \"totalDistanceText\": \"总路程估算，如 约18公里\",\n"
                + "  \"totalDurationText\": \"总耗时估算，如 约9小时30分钟\",\n"
                + "  \"estimatedBudget\": \"人均预算估算，如 ¥260-380/人\",\n"
                + "  \"stops\": [\n"
                + "    {\n"
                + "      \"order\": 1,\n"
                + "      \"day\": 1,\n"
                + "      \"name\": \"点位名称\",\n"
                + "      \"category\": \"景点/餐饮/住宿/自定义\",\n"
                + "      \"timeSlot\": \"09:00 - 11:00\",\n"
                + "      \"stayDuration\": \"2小时\",\n"
                + "      \"transitFromPrev\": \"交通方式、距离与耗时建议\",\n"
                + "      \"advice\": \"具体游玩建议、拍照/美食/避坑贴士\"\n"
                + "    }\n"
                + "  ],\n"
                + "  \"tips\": [\"贴士1\", \"贴士2\", \"贴士3\"]\n"
                + "}";

        String userPrompt = "请严格按以下顺序规划全部 " + orderedMarkers.size() + " 个点位的旅游路线（一个都不能少）：\n"
                + markersText
                + "\n出行偏好：\n"
                + "- 交通方式：" + pref.transportMode + "\n"
                + "- 游玩节奏：" + pref.pace + "\n"
                + "- 出行主题：" + pref.theme + "\n"
                + "- 行程天数：" + pref.days + "天\n"
                + "- 每日出发时间：" + pref.startTime + "\n"
                + (pref.weatherContext != null && !pref.weatherContext.trim().isEmpty()
                ? "- 目的地实时天气参考：" + pref.weatherContext.trim() + "\n" : "")
                + (pref.realTransitContext != null && !pref.realTransitContext.trim().isEmpty()
                ? "- 高德实时公交地铁查询结果：\n" + pref.realTransitContext.trim() + "\n" : "")
                + (pref.extraNote != null && !pref.extraNote.trim().isEmpty()
                ? "- 补充要求：" + pref.extraNote.trim() + "\n" : "");

        String model = (config.model == null || config.model.trim().isEmpty())
                ? "deepseek-flash" : config.model.trim();
        boolean isAnthropic = config.isAnthropic();
        String endpoint = normalizeChatEndpoint(config.baseUrl, config.protocol);
        String key = config.apiKey.trim();

        String content;
        if (isAnthropic) {
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("max_tokens", 4096);
            body.put("temperature", 0.6);
            body.put("system", systemPrompt);
            JSONArray messages = new JSONArray();
            JSONObject usrMsg = new JSONObject();
            usrMsg.put("role", "user");
            usrMsg.put("content", userPrompt);
            messages.put(usrMsg);
            body.put("messages", messages);

            String respStr = sendHttp("POST", endpoint, buildAuthHeaders(key, true),
                    body.toString(), 15000, 90000);
            content = extractAnthropicContent(new JSONObject(respStr));
            if (content.isEmpty()) {
                throw new IllegalStateException("Anthropic 接口未返回文本内容");
            }
        } else {
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("temperature", 0.6);
            boolean addedEffort = false;
            if (model.toLowerCase(Locale.US).contains("deepseek-flash")
                    || model.toLowerCase(Locale.US).contains("deepseek-v4")) {
                body.put("reasoning_effort", "low");
                addedEffort = true;
            }
            JSONArray messages = new JSONArray();
            JSONObject sysMsg = new JSONObject();
            sysMsg.put("role", "system");
            sysMsg.put("content", systemPrompt);
            messages.put(sysMsg);
            JSONObject usrMsg = new JSONObject();
            usrMsg.put("role", "user");
            usrMsg.put("content", userPrompt);
            messages.put(usrMsg);
            body.put("messages", messages);

            String respStr;
            try {
                respStr = sendHttp("POST", endpoint, buildAuthHeaders(key, false),
                        body.toString(), 15000, 90000);
            } catch (Exception firstErr) {
                if (addedEffort && firstErr.getMessage() != null && firstErr.getMessage().contains("HTTP 400")) {
                    body.remove("reasoning_effort");
                    respStr = sendHttp("POST", endpoint, buildAuthHeaders(key, false),
                            body.toString(), 15000, 90000);
                } else {
                    throw firstErr;
                }
            }

            JSONObject root = new JSONObject(respStr);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new IllegalStateException("大模型未返回结果");
            }
            JSONObject msgObj = choices.getJSONObject(0).getJSONObject("message");
            content = msgObj.optString("content", "").trim();
            if (content.isEmpty()) {
                content = msgObj.optString("reasoning_content", "").trim();
            }
        }

        String cleanedJson = extractJsonObject(content);
        RoutePlan plan = RoutePlan.fromJson(cleanedJson);
        plan.engineType = RoutePlan.ENGINE_AI;
        String protoLabel = isAnthropic ? "Anthropic" : "OpenAI";
        plan.engineNotice = "由 AI 大模型实时生成（" + protoLabel + " · " + model + "）";

        reconcileStopsWithMarkers(plan, orderedMarkers, pref);
        return plan;
    }

    private static String extractAnthropicContent(JSONObject root) {
        if (root == null) return "";
        JSONArray contentArr = root.optJSONArray("content");
        if (contentArr == null) return "";
        StringBuilder textOut = new StringBuilder();
        StringBuilder thinkingFallback = new StringBuilder();
        for (int i = 0; i < contentArr.length(); i++) {
            JSONObject blk = contentArr.optJSONObject(i);
            if (blk == null) continue;
            String type = blk.optString("type", "");
            if ("text".equals(type)) {
                textOut.append(blk.optString("text", ""));
            } else if ("thinking".equals(type)) {
                thinkingFallback.append(blk.optString("thinking", ""));
            }
        }
        String text = textOut.toString().trim();
        return !text.isEmpty() ? text : thinkingFallback.toString().trim();
    }

    private static List<String> parseModelIds(String resp) throws Exception {
        List<String> out = new ArrayList<>();
        JSONObject root = new JSONObject(resp);
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) arr = root.optJSONArray("models");
        if (arr != null) {
            LinkedHashSet<String> seen = new LinkedHashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                Object item = arr.opt(i);
                String id = "";
                if (item instanceof JSONObject) {
                    id = ((JSONObject) item).optString("id", "").trim();
                    if (id.isEmpty()) id = ((JSONObject) item).optString("name", "").trim();
                } else if (item instanceof String) {
                    id = ((String) item).trim();
                }
                if (!id.isEmpty()) seen.add(id);
            }
            out.addAll(seen);
        }
        return out;
    }

    private static void reconcileStopsWithMarkers(RoutePlan plan,
                                                  List<MapMarker> orderedMarkers,
                                                  LocalRouteGenerator.RoutePreference pref) {
        if (plan == null || orderedMarkers == null || orderedMarkers.isEmpty()) return;
        List<RoutePlan.RouteStop> rawStops = new ArrayList<>(plan.stops);
        boolean[] used = new boolean[rawStops.size()];
        List<RoutePlan.RouteStop> reconciled = new ArrayList<>();

        for (int i = 0; i < orderedMarkers.size(); i++) {
            MapMarker m = orderedMarkers.get(i);
            RoutePlan.RouteStop matched = null;

            for (int j = 0; j < rawStops.size(); j++) {
                if (used[j]) continue;
                String sn = rawStops.get(j).name == null ? "" : rawStops.get(j).name.trim();
                if (sn.equalsIgnoreCase(m.name)
                        || (sn.length() >= 2 && m.name.contains(sn))
                        || (m.name.length() >= 2 && sn.contains(m.name))) {
                    matched = rawStops.get(j);
                    used[j] = true;
                    break;
                }
            }
            if (matched == null && i < rawStops.size() && !used[i]) {
                matched = rawStops.get(i);
                used[i] = true;
            }
            if (matched == null) {
                matched = new RoutePlan.RouteStop();
                matched.day = Math.min(Math.max(1, pref.days),
                        1 + (i * Math.max(1, pref.days)) / Math.max(1, orderedMarkers.size()));
                matched.name = m.name;
                matched.category = m.category;
                matched.stayDuration = "餐饮".equals(m.category) ? "1小时15分钟" : "2小时";
                matched.timeSlot = "按序顺游";
                if (i == 0) {
                    matched.transitFromPrev = "从出发点前往第 1 站，建议提前规划出发时间";
                } else {
                    MapMarker prev = orderedMarkers.get(i - 1);
                    double km = LocalRouteGenerator.haversineKm(prev.latitude, prev.longitude, m.latitude, m.longitude);
                    matched.transitFromPrev = String.format(Locale.CHINA,
                            "从「%s」出发，直线约 %.1f 公里，推荐 %s 前往", prev.name, km, pref.transportMode);
                }
                matched.advice = (m.remark != null && !m.remark.trim().isEmpty())
                        ? m.remark.trim()
                        : "建议结合现场人流安排游览与拍照时间，提前确认营业时段。";
            }

            matched.order = i + 1;
            if (matched.day <= 0) matched.day = 1;
            if (matched.name == null || matched.name.trim().isEmpty()) matched.name = m.name;
            if (matched.category == null || matched.category.trim().isEmpty()) matched.category = m.category;
            matched.latitude = m.latitude;
            matched.longitude = m.longitude;
            matched.transitFromPrev = cleanTransitPrefix(matched.transitFromPrev, i == 0);
            reconciled.add(matched);
        }

        plan.stops.clear();
        plan.stops.addAll(reconciled);
    }

    private static String cleanTransitPrefix(String raw, boolean isFirst) {
        if (raw == null) return isFirst ? "起点集合出发" : "";
        String s = raw.trim();
        while (s.startsWith("—") || s.startsWith("-") || s.startsWith("–") || s.startsWith("－")) {
            s = s.substring(1).trim();
        }
        if (s.startsWith("（") && s.endsWith("）") && s.length() > 2) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.startsWith("(") && s.endsWith(")") && s.length() > 2) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.isEmpty() || "无".equals(s) || "起点".equals(s)) {
            return isFirst ? "起点集合出发" : "按路线前往下一站";
        }
        return s;
    }

    public static String normalizeChatEndpoint(String baseUrl, String protocol) {
        boolean isAnthropic = PROTOCOL_ANTHROPIC.equalsIgnoreCase(protocol);
        String u = baseUrl == null ? "" : baseUrl.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);

        if (isAnthropic) {
            if (u.isEmpty()) return "https://api.deepseek.com/anthropic/v1/messages";
            if (u.endsWith("/messages")) return u;
            // Smart DeepSeek conversion: root or OpenAI URL -> /anthropic/v1/messages
            if (u.contains("api.deepseek.com")) {
                if (u.endsWith("/v1/chat/completions")) {
                    return u.substring(0, u.length() - "/v1/chat/completions".length()) + "/anthropic/v1/messages";
                }
                if (u.endsWith("/anthropic/v1")) return u + "/messages";
                if (u.endsWith("/anthropic")) return u + "/v1/messages";
                if (u.endsWith("/v1")) {
                    return u.substring(0, u.length() - "/v1".length()) + "/anthropic/v1/messages";
                }
                return u + "/anthropic/v1/messages";
            }
            if (u.endsWith("/v1/chat/completions")) {
                return u.substring(0, u.length() - "/v1/chat/completions".length()) + "/v1/messages";
            }
            if (u.endsWith("/v1") || u.endsWith("/v4")) return u + "/messages";
            return u + "/v1/messages";
        } else {
            if (u.isEmpty()) return "https://api.deepseek.com/v1/chat/completions";
            if (u.endsWith("/chat/completions")) return u;
            if (u.endsWith("/anthropic/v1/messages")) {
                return u.substring(0, u.length() - "/anthropic/v1/messages".length()) + "/v1/chat/completions";
            }
            if (u.endsWith("/anthropic/v1")) {
                return u.substring(0, u.length() - "/anthropic/v1".length()) + "/v1/chat/completions";
            }
            if (u.endsWith("/anthropic")) {
                return u.substring(0, u.length() - "/anthropic".length()) + "/v1/chat/completions";
            }
            if (u.endsWith("/v1/messages")) {
                return u.substring(0, u.length() - "/v1/messages".length()) + "/v1/chat/completions";
            }
            if (u.endsWith("/v1") || u.endsWith("/v4")) return u + "/chat/completions";
            return u + "/v1/chat/completions";
        }
    }

    private static class ModelProbe {
        final String url;
        final boolean useAnthropicHeaders;

        ModelProbe(String url, boolean useAnthropicHeaders) {
            this.url = url;
            this.useAnthropicHeaders = useAnthropicHeaders;
        }
    }

    private static List<ModelProbe> buildModelProbes(String baseUrl, boolean isAnthropic) {
        List<ModelProbe> probes = new ArrayList<>();
        String chatEndpoint = normalizeChatEndpoint(baseUrl, isAnthropic ? PROTOCOL_ANTHROPIC : PROTOCOL_OPENAI);
        if (isAnthropic) {
            if (chatEndpoint.endsWith("/messages")) {
                String anthModels = chatEndpoint.substring(0, chatEndpoint.length() - "/messages".length()) + "/models";
                probes.add(new ModelProbe(anthModels, true));
            }
            // Fallback for gateways (like DeepSeek) that expose /v1/models on OpenAI path
            String openaiChat = normalizeChatEndpoint(baseUrl, PROTOCOL_OPENAI);
            if (openaiChat.endsWith("/chat/completions")) {
                String openaiModels = openaiChat.substring(0, openaiChat.length() - "/chat/completions".length()) + "/models";
                probes.add(new ModelProbe(openaiModels, false));
            }
        } else {
            if (chatEndpoint.endsWith("/chat/completions")) {
                String primaryModels = chatEndpoint.substring(0, chatEndpoint.length() - "/chat/completions".length()) + "/models";
                probes.add(new ModelProbe(primaryModels, false));
            }
            try {
                URL u = new URL(chatEndpoint);
                String originModels = u.getProtocol() + "://" + u.getAuthority() + "/v1/models";
                boolean dup = false;
                for (ModelProbe p : probes) {
                    if (p.url.equals(originModels)) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) probes.add(new ModelProbe(originModels, false));
            } catch (Exception ignored) {
            }
        }
        return probes;
    }

    private static Map<String, String> buildAuthHeaders(String apiKey, boolean anthropicHeaders) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json");
        if (anthropicHeaders) {
            headers.put("x-api-key", apiKey);
            headers.put("anthropic-version", ANTHROPIC_VERSION);
        } else {
            headers.put("Authorization", "Bearer " + apiKey);
        }
        return headers;
    }

    private static String extractJsonObject(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return content.substring(start, end + 1);
        }
        return content;
    }

    private static String sendHttp(String method, String urlStr, Map<String, String> headers,
                                   String jsonBody, int connectTimeoutMs, int readTimeoutMs) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            if (headers != null) {
                for (Map.Entry<String, String> e : headers.entrySet()) {
                    conn.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                }
            }

            int code = conn.getResponseCode();
            InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (stream != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }
            }
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code + " " + sb.toString());
            }
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
