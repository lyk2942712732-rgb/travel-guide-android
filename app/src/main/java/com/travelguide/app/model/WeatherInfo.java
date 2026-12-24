package com.travelguide.app.model;

import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents real-time weather and 4-day forecast from Gaode Weather API (/v3/weather/weatherInfo).
 */
public class WeatherInfo {

    public boolean success;
    public String province = "";
    public String city = "";
    public String displayArea = "";
    public String adcode = "";
    public String weather = "";
    public String temperature = "";
    public String windDirection = "";
    public String windPower = "";
    public String humidity = "";
    public String reportTime = "";
    public List<DayForecast> forecasts = new ArrayList<>();

    public static class DayForecast {
        public String date = "";
        public String week = "";
        public String dayWeather = "";
        public String nightWeather = "";
        public String dayTemp = "";
        public String nightTemp = "";
        public String dayWind = "";
        public String dayPower = "";

        public String getWeekLabel(int index) {
            if (index == 0) return "今天";
            if (index == 1) return "明天";
            if (index == 2) return "后天";
            switch (week) {
                case "1": return "周一";
                case "2": return "周二";
                case "3": return "周三";
                case "4": return "周四";
                case "5": return "周五";
                case "6": return "周六";
                case "7": return "周日";
                default: return "近期";
            }
        }

        public String getShortDate() {
            if (date != null && date.length() >= 10) {
                return date.substring(5);
            }
            return date == null ? "" : date;
        }

        public String getWeatherRange() {
            if (TextUtils.isEmpty(nightWeather) || nightWeather.equals(dayWeather)) {
                return dayWeather;
            }
            return dayWeather + "转" + nightWeather;
        }
    }

    public String getShortAreaName() {
        String name = !TextUtils.isEmpty(displayArea) ? displayArea : city;
        if (name == null) return "";
        if (name.endsWith("市") && name.length() > 2) {
            return name.substring(0, name.length() - 1);
        }
        return name;
    }

    public String getCompactPillText() {
        String area = getShortAreaName();
        if (area.length() > 5) area = area.substring(0, 5);
        return area + " · " + weather + " " + temperature + "°C";
    }

    public String getTravelAdvice() {
        String w = weather == null ? "" : weather;
        boolean hasForecastRain = false;
        if (!forecasts.isEmpty()) {
            DayForecast today = forecasts.get(0);
            String tw = today.dayWeather + today.nightWeather;
            hasForecastRain = tw.contains("雨") || tw.contains("雪");
        }
        int tempVal = 20;
        try {
            tempVal = Integer.parseInt(temperature.trim());
        } catch (Exception ignored) {
        }

        if (w.contains("雪")) {
            return "降雪天气注意防滑保暖，优先安排交通便利点位";
        }
        if (w.contains("雷") || w.contains("暴雨") || w.contains("大雨")) {
            return "强降雨天气，建议携带雨具并优先游览室内场馆";
        }
        if (w.contains("雨")) {
            return "当前有降雨，出门请带雨具，注意防滑";
        }
        if (hasForecastRain) {
            return "今日晚些时候可能有雨，建议随身备伞";
        }
        if (tempVal <= 2) {
            return "气温偏低（" + tempVal + "°C），户外游览注意防风保暖";
        }
        if (tempVal <= 10) {
            return "体感微凉，建议穿着外套或叠穿衣物";
        }
        if (tempVal >= 32) {
            return "气温较高，注意防晒补水，午间可安排室内行程";
        }
        if (w.contains("晴")) {
            return "天气晴朗，非常适合户外漫步与拍照打卡";
        }
        return "气象条件较适宜，适合按计划出行游览";
    }

    public String toPromptContext() {
        if (!success) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(getShortAreaName()).append("当前实时天气：")
                .append(weather).append("，").append(temperature).append("°C")
                .append("，").append(windDirection).append("风").append(windPower).append("级")
                .append("，湿度").append(humidity).append("%");
        if (!forecasts.isEmpty()) {
            sb.append("；未来预报：");
            int lim = Math.min(3, forecasts.size());
            for (int i = 0; i < lim; i++) {
                DayForecast df = forecasts.get(i);
                if (i > 0) sb.append(" / ");
                sb.append(df.getWeekLabel(i)).append("(").append(df.getShortDate()).append(")")
                        .append(df.getWeatherRange()).append(" ")
                        .append(df.nightTemp).append("~").append(df.dayTemp).append("°C");
            }
        }
        return sb.toString();
    }
}
