package com.travelguide.app.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class RoutePlan implements Serializable {
    public static final String ENGINE_AI = "AI大模型";
    public static final String ENGINE_LOCAL = "本地规则引擎";

    public String title;
    public String summary;
    public String totalDistanceText;
    public String totalDurationText;
    public String estimatedBudget;
    public String engineType;
    public String engineNotice;
    public List<RouteStop> stops = new ArrayList<>();
    public List<String> tips = new ArrayList<>();

    public static class RouteStop implements Serializable {
        public int order;
        public int day;
        public String name;
        public String category;
        public String timeSlot;
        public String stayDuration;
        public String transitFromPrev;
        public String advice;
        public double latitude;
        public double longitude;
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("title", title == null ? "" : title);
            obj.put("summary", summary == null ? "" : summary);
            obj.put("totalDistanceText", totalDistanceText == null ? "" : totalDistanceText);
            obj.put("totalDurationText", totalDurationText == null ? "" : totalDurationText);
            obj.put("estimatedBudget", estimatedBudget == null ? "" : estimatedBudget);
            obj.put("engineType", engineType == null ? ENGINE_LOCAL : engineType);
            obj.put("engineNotice", engineNotice == null ? "" : engineNotice);

            JSONArray stopsArr = new JSONArray();
            for (RouteStop s : stops) {
                JSONObject sj = new JSONObject();
                sj.put("order", s.order);
                sj.put("day", s.day);
                sj.put("name", s.name == null ? "" : s.name);
                sj.put("category", s.category == null ? "" : s.category);
                sj.put("timeSlot", s.timeSlot == null ? "" : s.timeSlot);
                sj.put("stayDuration", s.stayDuration == null ? "" : s.stayDuration);
                sj.put("transitFromPrev", s.transitFromPrev == null ? "" : s.transitFromPrev);
                sj.put("advice", s.advice == null ? "" : s.advice);
                sj.put("latitude", s.latitude);
                sj.put("longitude", s.longitude);
                stopsArr.put(sj);
            }
            obj.put("stops", stopsArr);

            JSONArray tipsArr = new JSONArray();
            for (String t : tips) {
                tipsArr.put(t);
            }
            obj.put("tips", tipsArr);
        } catch (Exception ignored) {
        }
        return obj;
    }

    public static RoutePlan fromJson(String jsonStr) {
        RoutePlan plan = new RoutePlan();
        if (jsonStr == null || jsonStr.trim().isEmpty()) {
            return plan;
        }
        try {
            JSONObject obj = new JSONObject(jsonStr);
            plan.title = obj.optString("title", "定制旅游路线");
            plan.summary = obj.optString("summary", "");
            plan.totalDistanceText = obj.optString("totalDistanceText", "");
            plan.totalDurationText = obj.optString("totalDurationText", "");
            plan.estimatedBudget = obj.optString("estimatedBudget", "");
            plan.engineType = obj.optString("engineType", ENGINE_LOCAL);
            plan.engineNotice = obj.optString("engineNotice", "");

            JSONArray stopsArr = obj.optJSONArray("stops");
            if (stopsArr != null) {
                for (int i = 0; i < stopsArr.length(); i++) {
                    JSONObject sj = stopsArr.optJSONObject(i);
                    if (sj == null) continue;
                    RouteStop s = new RouteStop();
                    s.order = sj.optInt("order", i + 1);
                    s.day = sj.optInt("day", 1);
                    s.name = sj.optString("name", "");
                    s.category = sj.optString("category", "景点");
                    s.timeSlot = sj.optString("timeSlot", "");
                    s.stayDuration = sj.optString("stayDuration", "");
                    s.transitFromPrev = sj.optString("transitFromPrev", "");
                    s.advice = sj.optString("advice", "");
                    s.latitude = sj.optDouble("latitude", 0);
                    s.longitude = sj.optDouble("longitude", 0);
                    plan.stops.add(s);
                }
            }

            JSONArray tipsArr = obj.optJSONArray("tips");
            if (tipsArr != null) {
                for (int i = 0; i < tipsArr.length(); i++) {
                    String t = tipsArr.optString(i, "");
                    if (!t.isEmpty()) plan.tips.add(t);
                }
            }
        } catch (Exception ignored) {
        }
        return plan;
    }
}
