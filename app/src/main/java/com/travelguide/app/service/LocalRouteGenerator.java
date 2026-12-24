package com.travelguide.app.service;

import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.RoutePlan;

import java.util.List;
import java.util.Locale;

/**
 * Local intelligent rule-based route planning engine (offline/no-API-key fallback).
 * Respects exact user marker order, computes real Haversine or Gaode road distances,
 * schedules coherent time slots across days, and provides tailored transit & sightseeing advice.
 */
public class LocalRouteGenerator {

    public static class RoutePreference {
        public String transportMode = "公共交通(地铁/公交)";
        public String pace = "经典适中";
        public String theme = "文化打卡";
        public int days = 1;
        public String startTime = "09:00";
        public String extraNote = "";
        public String weatherContext = "";
        public String realTransitContext = "";

        public String toSummary() {
            String base = transportMode + " · " + pace + " · " + theme + " · " + days + "天";
            if (extraNote != null && !extraNote.trim().isEmpty()) {
                base += " (" + extraNote.trim() + ")";
            }
            return base;
        }
    }

    public static RoutePlan generate(List<MapMarker> orderedMarkers,
                                     RoutePreference pref,
                                     String fallbackReason,
                                     String amapKey,
                                     boolean tryAmapMetrics) {
        RoutePlan plan = new RoutePlan();
        plan.engineType = RoutePlan.ENGINE_LOCAL;
        plan.engineNotice = (fallbackReason == null || fallbackReason.isEmpty())
                ? "当前使用本地智能规则引擎生成路线（支持离线演示，也可在“我的-AI接口配置”中接入大模型API）"
                : fallbackReason;

        if (orderedMarkers == null || orderedMarkers.isEmpty()) {
            plan.title = "空路线";
            plan.summary = "请至少勾选 1 个地图标记点后再生成路线。";
            return plan;
        }

        int days = Math.max(1, Math.min(pref.days, orderedMarkers.size()));
        int startMinutesOfDay = parseTimeMinutes(pref.startTime, 9 * 60);

        String firstName = orderedMarkers.get(0).name;
        String lastName = orderedMarkers.get(orderedMarkers.size() - 1).name;
        plan.title = orderedMarkers.size() == 1
                ? firstName + " 精选微旅行"
                : String.format(Locale.CHINA, "%s → %s（%d日%d点定制路线）",
                shorten(firstName), shorten(lastName), days, orderedMarkers.size());

        int perDay = (int) Math.ceil(orderedMarkers.size() / (double) days);
        double totalDistanceKm = 0.0;
        int totalMinutes = 0;
        int estimatedCostYuan = 0;

        int currentDay = 1;
        int clockMinutes = startMinutesOfDay;

        for (int i = 0; i < orderedMarkers.size(); i++) {
            MapMarker marker = orderedMarkers.get(i);
            int targetDay = Math.min(days, (i / perDay) + 1);
            if (targetDay != currentDay) {
                currentDay = targetDay;
                clockMinutes = startMinutesOfDay;
            }

            RoutePlan.RouteStop stop = new RoutePlan.RouteStop();
            stop.order = i + 1;
            stop.day = currentDay;
            stop.name = marker.name;
            stop.category = marker.category;
            stop.latitude = marker.latitude;
            stop.longitude = marker.longitude;

            // Transit from previous stop on the same day
            if (i == 0 || (i % perDay == 0)) {
                stop.transitFromPrev = String.format(Locale.CHINA, "Day %d 起点出发（建议 %s 准时集合）",
                        currentDay, formatMinutes(clockMinutes));
            } else {
                MapMarker prev = orderedMarkers.get(i - 1);
                double km = haversineKm(prev.latitude, prev.longitude, marker.latitude, marker.longitude);
                int transitMin;
                boolean usedAmap = false;

                if (tryAmapMetrics && amapKey != null && !amapKey.isEmpty() && i <= 6) {
                    AMapApiService.LegMetrics lm = AMapApiService.queryLegMetrics(
                            amapKey, prev.latitude, prev.longitude, marker.latitude, marker.longitude, pref.transportMode);
                    if (lm.fromAmap) {
                        km = lm.distanceMeters / 1000.0;
                        transitMin = lm.durationMinutes;
                        usedAmap = true;
                    } else {
                        transitMin = estimateTransitMinutes(km, pref.transportMode);
                    }
                } else {
                    transitMin = estimateTransitMinutes(km, pref.transportMode);
                }

                // Adjust transit time slightly for public transit mode when driving duration was fetched
                if (usedAmap && pref.transportMode.contains("公共")) {
                    transitMin = Math.max(8, (int) Math.round(transitMin * 1.45));
                }

                totalDistanceKm += km;
                totalMinutes += transitMin;
                clockMinutes += transitMin;

                String modeSuggestion = buildTransitSuggestion(km, pref.transportMode);
                stop.transitFromPrev = String.format(Locale.CHINA,
                        "距上一站约 %.1f 公里 · %s（约 %d 分钟%s）",
                        km, modeSuggestion, transitMin, usedAmap ? "，高德实时路网" : "");
            }

            int stayMin = estimateStayMinutes(marker.category, pref.pace);
            int endClock = clockMinutes + stayMin;
            stop.timeSlot = formatMinutes(clockMinutes) + " - " + formatMinutes(endClock);
            stop.stayDuration = formatDuration(stayMin);
            stop.advice = buildAdvice(marker, pref, clockMinutes);

            clockMinutes = endClock;
            totalMinutes += stayMin;
            estimatedCostYuan += estimateStopCost(marker.category);

            plan.stops.add(stop);
        }

        plan.totalDistanceText = String.format(Locale.CHINA, "约 %.1f 公里", totalDistanceKm);
        plan.totalDurationText = formatDuration(totalMinutes);
        plan.estimatedBudget = String.format(Locale.CHINA, "约 ¥%d - ¥%d /人",
                Math.max(80, estimatedCostYuan), Math.max(160, (int) (estimatedCostYuan * 1.35)));

        plan.summary = String.format(Locale.CHINA,
                "已按您设定的 %d 个点位顺序，结合「%s」「%s」与「%s」偏好规划 %d 日连贯行程，串联景点游览与食宿补给，总路程%s，预计耗时%s。",
                orderedMarkers.size(), pref.transportMode, pref.pace, pref.theme, days,
                plan.totalDistanceText, plan.totalDurationText);

        plan.tips.add("建议提前在景区官方渠道确认预约规则与开放时段，热门点位优先上午或傍晚错峰游览。");
        if (totalDistanceKm > 80) {
            plan.tips.add("本行程跨度较大（约 " + String.format(Locale.CHINA, "%.0f", totalDistanceKm) + " 公里），城际路段建议提前预订高铁/航班，同城段按「" + pref.transportMode + "」衔接。");
        } else {
            plan.tips.add("同城移动已按「" + pref.transportMode + "」估算，高峰时段建议灵活结合地铁与步行减少堵车耗时。");
        }
        if (pref.extraNote != null && !pref.extraNote.trim().isEmpty()) {
            plan.tips.add("已参考补充要求「" + pref.extraNote.trim() + "」，实际游玩中可根据体力和排队情况灵活调整停留时长。");
        } else {
            plan.tips.add("可在上方调整点位顺序，随时重新生成并对比路线方案。");
        }

        return plan;
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    private static int estimateTransitMinutes(double km, String transportMode) {
        if (km < 0.25) return 4;
        if (km > 300) return Math.max(90, (int) Math.round((km / 240.0) * 60) + 45);
        if (km > 80) return Math.max(45, (int) Math.round((km / 160.0) * 60) + 25);
        if (transportMode != null && transportMode.contains("步行")) {
            return Math.max(5, (int) Math.round((km * 1.25 / 4.2) * 60));
        } else if (transportMode != null && transportMode.contains("打车")) {
            return Math.max(6, (int) Math.round((km * 1.3 / 26.0) * 60) + 4);
        } else {
            if (km <= 1.2) return Math.max(6, (int) Math.round((km * 1.2 / 4.5) * 60));
            return Math.max(12, (int) Math.round((km * 1.35 / 18.0) * 60) + 6);
        }
    }

    private static String buildTransitSuggestion(double km, String transportMode) {
        if (km > 500) return "跨城远途，建议高铁或民航直达";
        if (km > 80) return "城际出行，建议高铁/动车或自驾";
        if (km <= 0.9) return "建议步行前往";
        if (transportMode != null && transportMode.contains("步行")) {
            return km <= 2.5 ? "步行可达" : "距离较远，建议步行结合骑行或公交";
        }
        if (transportMode != null && transportMode.contains("打车")) {
            return "打车/自驾直达";
        }
        return km <= 2.2 ? "步行或骑行/短途公交" : "地铁/公交接驳（也可打车直达）";
    }

    private static int estimateStayMinutes(String category, String pace) {
        int base;
        if (PoiItem.CAT_FOOD.equals(category)) base = 70;
        else if (PoiItem.CAT_HOTEL.equals(category)) base = 45;
        else if (PoiItem.CAT_ATTRACTION.equals(category)) base = 105;
        else base = 60;

        if ("轻松休闲".equals(pace)) return (int) Math.round(base * 1.25);
        if ("紧凑打卡".equals(pace)) return (int) Math.round(base * 0.78);
        return base;
    }

    private static int estimateStopCost(String category) {
        if (PoiItem.CAT_FOOD.equals(category)) return 85;
        if (PoiItem.CAT_HOTEL.equals(category)) return 480;
        if (PoiItem.CAT_ATTRACTION.equals(category)) return 45;
        return 30;
    }

    private static String buildAdvice(MapMarker marker, RoutePreference pref, int arrivalMinutes) {
        StringBuilder sb = new StringBuilder();
        if (PoiItem.CAT_FOOD.equals(marker.category)) {
            sb.append("美食打卡站：建议避开12:00-13:00及18:00-19:00高峰，可提前在手机端线上取号，品尝招牌地道风味。");
        } else if (PoiItem.CAT_HOTEL.equals(marker.category)) {
            sb.append("住宿休整站：可办理入住/寄存行李、稍作充电休息；晚上周边散步氛围极佳。");
        } else if (PoiItem.CAT_ATTRACTION.equals(marker.category)) {
            if (arrivalMinutes < 10 * 60) {
                sb.append("晨间光线柔和且游客较少，非常适合慢逛细品与拍照打卡。");
            } else if (arrivalMinutes >= 16 * 60) {
                sb.append("傍晚时分光影层次丰富，适合欣赏日落或夜景灯光，注意景区最晚入园时间。");
            } else {
                sb.append("核心游览时段，建议沿着主要观景点游览并预留自由拍照时间。");
            }
            if ("美食寻味".equals(pref.theme)) {
                sb.append(" 顺路可留意周边特色茶饮或老字号小吃。");
            } else if ("亲子/摄影".equals(pref.theme)) {
                sb.append(" 推荐寻找开阔观景位取景并注意防晒补水。");
            }
        } else {
            sb.append("自定义兴趣点：按行程节奏自由探索打卡，留出机动时间。");
        }
        if (marker.remark != null && !marker.remark.trim().isEmpty()) {
            sb.append("\n个人备注：").append(marker.remark.trim());
        }
        return sb.toString();
    }

    private static int parseTimeMinutes(String timeStr, int fallback) {
        try {
            String[] parts = timeStr.trim().split(":");
            int h = Integer.parseInt(parts[0]);
            int m = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            if (h >= 0 && h <= 23 && m >= 0 && m <= 59) return h * 60 + m;
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static String formatMinutes(int totalMin) {
        int wrapped = totalMin % (24 * 60);
        int h = wrapped / 60;
        int m = wrapped % 60;
        return String.format(Locale.CHINA, "%02d:%02d", h, m);
    }

    private static String formatDuration(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        if (h <= 0) return m + "分钟";
        if (m == 0) return h + "小时";
        return h + "小时" + m + "分钟";
    }

    private static String shorten(String name) {
        if (name == null) return "";
        int idx = name.indexOf('(');
        if (idx > 0) name = name.substring(0, idx);
        return name.length() > 7 ? name.substring(0, 7) : name;
    }
}
