package com.travelguide.app.util;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.travelguide.app.R;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.model.WeatherInfo;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.service.LocalRouteGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Shared human-centered interaction utilities:
 * - One-tap clipboard copy
 * - External map navigation via Android geo: intent
 * - Immersive fullscreen photo gallery preview
 * - Smart TSP nearest-neighbor + 2-opt route ordering
 * - Structured route share text formatter
 */
public class UiFeedbackUtil {

    public static void copyToClipboard(Context context, String label, String text, String toastMsg) {
        if (context == null || TextUtils.isEmpty(text)) return;
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show();
        }
    }

    public static void openExternalNavigation(Context context, double lat, double lng, String placeName) {
        if (context == null) return;
        String safeName = TextUtils.isEmpty(placeName) ? "目的地" : placeName.trim();
        String uriStr = String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                lat, lng, lat, lng, Uri.encode(safeName));
        Intent geoIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uriStr));
        if (geoIntent.resolveActivity(context.getPackageManager()) != null) {
            context.startActivity(Intent.createChooser(geoIntent, "选择地图导航前往「" + safeName + "」"));
        } else {
            // Graceful web/clipboard fallback when running on minimal emulator without third-party map apps
            String webUrl = String.format(Locale.US,
                    "https://uri.amap.com/marker?position=%.6f,%.6f&name=%s",
                    lng, lat, Uri.encode(safeName));
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl));
            if (browserIntent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(browserIntent);
            } else {
                copyToClipboard(context, "目的地坐标",
                        safeName + " (" + String.format(Locale.US, "%.5f, %.5f", lat, lng) + ")",
                        "未检测到外部地图应用，已复制坐标以便粘贴导航");
            }
        }
    }

    public static void showFullscreenImageViewer(Context context, List<String> paths, int startIndex) {
        if (context == null || paths == null || paths.isEmpty()) return;
        final int[] index = {Math.max(0, Math.min(startIndex, paths.size() - 1))};

        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        }

        float d = context.getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Color.parseColor("#F00B0D12"));

        ImageView imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(imageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top bar: Counter + Close
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding((int) (18 * d), (int) (36 * d), (int) (18 * d), (int) (12 * d));

        TextView tvCounter = new TextView(context);
        tvCounter.setTextColor(Color.WHITE);
        tvCounter.setTextSize(14f);
        tvCounter.setBackgroundResource(R.drawable.bg_pill_dark_glass);
        tvCounter.setPadding((int) (12 * d), (int) (5 * d), (int) (12 * d), (int) (5 * d));

        View spacer = new View(context);
        TextView btnClose = new TextView(context);
        btnClose.setText("关闭");
        btnClose.setTextColor(Color.WHITE);
        btnClose.setTextSize(13f);
        btnClose.setBackgroundResource(R.drawable.bg_pill_dark_glass);
        btnClose.setPadding((int) (14 * d), (int) (6 * d), (int) (14 * d), (int) (6 * d));
        btnClose.setOnClickListener(v -> dialog.dismiss());

        topBar.addView(tvCounter);
        topBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        topBar.addView(btnClose);
        root.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Bottom prev/next controls when multiple photos
        LinearLayout navBar = new LinearLayout(context);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setGravity(Gravity.CENTER);
        navBar.setPadding(0, 0, 0, (int) (36 * d));

        TextView btnPrev = new TextView(context);
        btnPrev.setText("‹ 上一张");
        btnPrev.setTextColor(Color.WHITE);
        btnPrev.setTextSize(13f);
        btnPrev.setBackgroundResource(R.drawable.bg_pill_dark_glass);
        btnPrev.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));

        TextView btnNext = new TextView(context);
        btnNext.setText("下一张 ›");
        btnNext.setTextColor(Color.WHITE);
        btnNext.setTextSize(13f);
        btnNext.setBackgroundResource(R.drawable.bg_pill_dark_glass);
        btnNext.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nextLp.setMarginStart((int) (16 * d));

        navBar.addView(btnPrev);
        navBar.addView(btnNext, nextLp);
        if (paths.size() > 1) {
            root.addView(navBar, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        }

        Runnable render = () -> {
            tvCounter.setText((index[0] + 1) + " / " + paths.size());
            ImageStorageUtil.loadImage(context, imageView, paths.get(index[0]), R.drawable.bg_photo_placeholder);
            btnPrev.setAlpha(index[0] > 0 ? 1.0f : 0.35f);
            btnNext.setAlpha(index[0] < paths.size() - 1 ? 1.0f : 0.35f);
        };
        render.run();

        btnPrev.setOnClickListener(v -> {
            if (index[0] > 0) {
                index[0]--;
                render.run();
            }
        });
        btnNext.setOnClickListener(v -> {
            if (index[0] < paths.size() - 1) {
                index[0]++;
                render.run();
            }
        });
        imageView.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(root);
        dialog.show();
    }

    /**
     * Computes total sequential Haversine span in km for a list of markers.
     */
    public static double computeTotalSpanKm(List<MapMarker> list) {
        if (list == null || list.size() < 2) return 0;
        double sum = 0;
        for (int i = 1; i < list.size(); i++) {
            MapMarker a = list.get(i - 1);
            MapMarker b = list.get(i);
            sum += LocalRouteGenerator.haversineKm(a.latitude, a.longitude, b.latitude, b.longitude);
        }
        return sum;
    }

    /**
     * Optimizes the visiting order of markers to minimize total backtracking distance.
     * Keeps the first marker as the starting anchor, applies Nearest-Neighbor followed by 2-opt refinement.
     */
    public static List<MapMarker> optimizeMarkerRouteOrder(List<MapMarker> input) {
        if (input == null || input.size() <= 2) {
            return input == null ? new ArrayList<>() : new ArrayList<>(input);
        }
        List<MapMarker> remaining = new ArrayList<>(input);
        List<MapMarker> route = new ArrayList<>();
        // Anchor the user's first stop as the starting point
        route.add(remaining.remove(0));

        while (!remaining.isEmpty()) {
            MapMarker last = route.get(route.size() - 1);
            int bestIdx = 0;
            double bestDist = Double.MAX_VALUE;
            for (int i = 0; i < remaining.size(); i++) {
                MapMarker cand = remaining.get(i);
                double d = LocalRouteGenerator.haversineKm(last.latitude, last.longitude, cand.latitude, cand.longitude);
                if (d < bestDist) {
                    bestDist = d;
                    bestIdx = i;
                }
            }
            route.add(remaining.remove(bestIdx));
        }

        // 2-opt improvement (open path, keeping index 0 fixed)
        boolean improved = true;
        int n = route.size();
        while (improved && n >= 4) {
            improved = false;
            for (int i = 1; i < n - 1; i++) {
                for (int k = i + 1; k < n; k++) {
                    List<MapMarker> candidate = new ArrayList<>(route);
                    Collections.reverse(candidate.subList(i, k + 1));
                    if (computeTotalSpanKm(candidate) + 0.01 < computeTotalSpanKm(route)) {
                        route = candidate;
                        improved = true;
                    }
                }
            }
        }
        return route;
    }

    public static String formatRouteShareText(RoutePlan plan) {
        if (plan == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(plan.title).append("\n");
        sb.append("总路程：").append(plan.totalDistanceText)
                .append(" | 总耗时：").append(plan.totalDurationText)
                .append(" | 预算：").append(plan.estimatedBudget).append("\n\n");
        if (!TextUtils.isEmpty(plan.summary)) {
            sb.append(plan.summary).append("\n\n");
        }
        for (RoutePlan.RouteStop s : plan.stops) {
            sb.append(s.order).append(". ").append(s.name)
                    .append("（Day ").append(Math.max(1, s.day)).append(" ")
                    .append(s.timeSlot).append("）\n");
            if (s.transitFromPrev != null && !s.transitFromPrev.isEmpty()) {
                sb.append("   交通：").append(s.transitFromPrev).append("\n");
            }
            if (s.advice != null && !s.advice.isEmpty()) {
                sb.append("   建议：").append(s.advice).append("\n");
            }
        }
        return sb.toString();
    }

    public static int getWeatherIconRes(String weather) {
        if (weather == null) return R.drawable.ic_weather_cloud;
        if (weather.contains("雪")) return R.drawable.ic_weather_snow;
        if (weather.contains("雨") || weather.contains("雷")) return R.drawable.ic_weather_rain;
        if (weather.contains("晴")) return R.drawable.ic_weather_sun;
        return R.drawable.ic_weather_cloud;
    }

    /**
     * Shows a refined editorial weather & 4-day forecast dialog with optional refresh callback.
     */
    public static void showWeatherForecastDialog(Context context, WeatherInfo info, Runnable onRefreshCurrent) {
        if (context == null || info == null || !info.success) return;
        float d = context.getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F7F6F2"));

        // Dark charcoal live weather hero header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor("#1C1F26"));
        header.setPadding((int) (20 * d), (int) (18 * d), (int) (20 * d), (int) (18 * d));

        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvCity = new TextView(context);
        String titleArea = !TextUtils.isEmpty(info.displayArea) ? info.displayArea : info.city;
        if (!TextUtils.isEmpty(info.city) && !info.city.equals(titleArea)
                && !info.city.contains(titleArea) && !titleArea.contains(info.city)) {
            titleArea = info.city + " · " + titleArea;
        } else if (!TextUtils.isEmpty(info.city) && info.city.contains(titleArea)) {
            titleArea = info.city;
        }
        tvCity.setText(titleArea);
        tvCity.setTextColor(Color.WHITE);
        tvCity.setTextSize(17f);
        tvCity.setTypeface(null, android.graphics.Typeface.BOLD);
        topRow.addView(tvCity, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTime = new TextView(context);
        String shortReport = (info.reportTime != null && info.reportTime.length() >= 16)
                ? ("更新 " + info.reportTime.substring(11, 16)) : "实时天气";
        tvTime.setText(shortReport);
        tvTime.setTextColor(Color.parseColor("#9AA0B0"));
        tvTime.setTextSize(11f);
        topRow.addView(tvTime);
        header.addView(topRow);

        // Big Temp + Icon + Conditions Row
        LinearLayout midRow = new LinearLayout(context);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        midRow.setGravity(Gravity.CENTER_VERTICAL);
        midRow.setPadding(0, (int) (12 * d), 0, (int) (8 * d));

        ImageView ivIcon = new ImageView(context);
        ivIcon.setImageResource(getWeatherIconRes(info.weather));
        midRow.addView(ivIcon, new LinearLayout.LayoutParams((int) (36 * d), (int) (36 * d)));

        TextView tvTemp = new TextView(context);
        tvTemp.setText(info.temperature + "°C");
        tvTemp.setTextColor(Color.parseColor("#F3CFA0"));
        tvTemp.setTextSize(32f);
        tvTemp.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams tempLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tempLp.setMarginStart((int) (12 * d));
        midRow.addView(tvTemp, tempLp);

        LinearLayout metaCol = new LinearLayout(context);
        metaCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        metaLp.setMarginStart((int) (14 * d));

        TextView tvCond = new TextView(context);
        tvCond.setText(info.weather);
        tvCond.setTextColor(Color.WHITE);
        tvCond.setTextSize(15f);
        tvCond.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvWind = new TextView(context);
        tvWind.setText(info.windDirection + "风 " + info.windPower + "级 · 湿度 " + info.humidity + "%");
        tvWind.setTextColor(Color.parseColor("#C2C7D4"));
        tvWind.setTextSize(12f);

        metaCol.addView(tvCond);
        metaCol.addView(tvWind);
        midRow.addView(metaCol, metaLp);
        header.addView(midRow);

        // Smart travel advice bar
        TextView tvAdvice = new TextView(context);
        tvAdvice.setText("出游贴士：" + info.getTravelAdvice());
        tvAdvice.setTextColor(Color.parseColor("#F3CFA0"));
        tvAdvice.setTextSize(12f);
        tvAdvice.setBackgroundResource(R.drawable.bg_pill_dark_glass);
        tvAdvice.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
        header.addView(tvAdvice);

        root.addView(header);

        // 4-Day Forecast Rows
        LinearLayout listBox = new LinearLayout(context);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding((int) (18 * d), (int) (14 * d), (int) (18 * d), (int) (14 * d));

        TextView tvForecastTitle = new TextView(context);
        tvForecastTitle.setText("未来 4 天预报");
        tvForecastTitle.setTextColor(Color.parseColor("#181A1F"));
        tvForecastTitle.setTextSize(13f);
        tvForecastTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvForecastTitle.setPadding(0, 0, 0, (int) (8 * d));
        listBox.addView(tvForecastTitle);

        for (int i = 0; i < info.forecasts.size(); i++) {
            WeatherInfo.DayForecast df = info.forecasts.get(i);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, (int) (8 * d), 0, (int) (8 * d));

            TextView tvDay = new TextView(context);
            tvDay.setText(df.getWeekLabel(i) + " " + df.getShortDate());
            tvDay.setTextColor(Color.parseColor("#181A1F"));
            tvDay.setTextSize(13f);
            tvDay.setTypeface(null, i == 0 ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            row.addView(tvDay, new LinearLayout.LayoutParams((int) (86 * d), ViewGroup.LayoutParams.WRAP_CONTENT));

            ImageView ivDayIcon = new ImageView(context);
            ivDayIcon.setImageResource(getWeatherIconRes(df.dayWeather));
            row.addView(ivDayIcon, new LinearLayout.LayoutParams((int) (18 * d), (int) (18 * d)));

            TextView tvDayWeather = new TextView(context);
            tvDayWeather.setText(df.getWeatherRange());
            tvDayWeather.setTextColor(Color.parseColor("#5A606B"));
            tvDayWeather.setTextSize(12.5f);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            wLp.setMarginStart((int) (8 * d));
            row.addView(tvDayWeather, wLp);

            TextView tvRange = new TextView(context);
            tvRange.setText(df.nightTemp + "° ~ " + df.dayTemp + "°C");
            tvRange.setTextColor(Color.parseColor("#C85A32"));
            tvRange.setTextSize(13f);
            tvRange.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(tvRange);

            listBox.addView(row);
        }
        root.addView(listBox);

        androidx.appcompat.app.AlertDialog.Builder builder = new androidx.appcompat.app.AlertDialog.Builder(context)
                .setView(root)
                .setPositiveButton("知道了", null);
        if (onRefreshCurrent != null) {
            builder.setNeutralButton("刷新当前区域天气", (dialog, which) -> onRefreshCurrent.run());
        }
        builder.show();
    }

    /**
     * Shows a structured live Gaode Public Transit (subway + bus + walking + ticket fare + taxi comparison) dialog
     * for all sequential legs of the user's selected map markers.
     */
    public static void showPublicTransitGuideDialog(Context context, List<AMapApiService.TransitPlan> legs) {
        if (context == null || legs == null || legs.isEmpty()) return;
        float d = context.getResources().getDisplayMetrics().density;

        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F7F6F2"));

        // Dark charcoal header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor("#1C1F26"));
        header.setPadding((int) (20 * d), (int) (18 * d), (int) (20 * d), (int) (16 * d));

        TextView tvTitle = new TextView(context);
        tvTitle.setText("实时公交地铁接驳方案");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(17f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvSub = new TextView(context);
        tvSub.setText("高德综合公交实时测算 · 共 " + legs.size() + " 段接驳");
        tvSub.setTextColor(Color.parseColor("#F3CFA0"));
        tvSub.setTextSize(12f);
        tvSub.setPadding(0, (int) (4 * d), 0, 0);

        header.addView(tvTitle);
        header.addView(tvSub);
        root.addView(header);

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (14 * d));

        for (int i = 0; i < legs.size(); i++) {
            AMapApiService.TransitPlan leg = legs.get(i);
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Color.WHITE);
            card.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (12 * d));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = (int) (10 * d);
            card.setLayoutParams(cardLp);

            TextView tvLegTitle = new TextView(context);
            tvLegTitle.setText("第 " + (i + 1) + " 段：" + leg.fromName + " → " + leg.toName);
            tvLegTitle.setTextColor(Color.parseColor("#181A1F"));
            tvLegTitle.setTextSize(14f);
            tvLegTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(tvLegTitle);

            if (leg.success) {
                TextView tvMeta = new TextView(context);
                StringBuilder meta = new StringBuilder();
                meta.append("约 ").append(leg.durationMinutes).append(" 分钟");
                if (!leg.fareYuan.isEmpty()) meta.append(" · 公交票价 ").append(leg.fareYuan);
                if (leg.walkingMeters > 0) meta.append(" · 步行 ").append(leg.walkingMeters).append("m");
                if (!leg.taxiCostYuan.isEmpty()) meta.append(" · 打车参考 ").append(leg.taxiCostYuan);
                tvMeta.setText(meta.toString());
                tvMeta.setTextColor(Color.parseColor("#C85A32"));
                tvMeta.setTextSize(12f);
                tvMeta.setTypeface(null, android.graphics.Typeface.BOLD);
                tvMeta.setPadding(0, (int) (5 * d), 0, (int) (6 * d));
                card.addView(tvMeta);

                for (String st : leg.steps) {
                    TextView tvSt = new TextView(context);
                    tvSt.setText("• " + st);
                    tvSt.setTextColor(Color.parseColor("#5A606B"));
                    tvSt.setTextSize(12.5f);
                    tvSt.setPadding(0, (int) (2 * d), 0, (int) (2 * d));
                    card.addView(tvSt);
                }
            } else {
                TextView tvFallback = new TextView(context);
                tvFallback.setText("两地距离较近或跨城，建议步行、打车或乘坐高铁/大巴前往。");
                tvFallback.setTextColor(Color.parseColor("#8E94A0"));
                tvFallback.setTextSize(12f);
                tvFallback.setPadding(0, (int) (6 * d), 0, 0);
                card.addView(tvFallback);
            }
            body.addView(card);
        }

        root.addView(body);
        scroll.addView(root);

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setView(scroll)
                .setPositiveButton("知道了", null)
                .show();
    }

    /**
     * Shows 2-3 recommended full-route multi-mode transport plans (Driving/Taxi, Public Transit,
     * Cycling, Walking) with real total durations & costs, plus per-leg detailed breakdowns.
     */
    public static void showMultiModeTransportDialog(Context context, AMapApiService.RouteTransportSummary summary) {
        if (context == null || summary == null || summary.legs.isEmpty()) return;
        float d = context.getResources().getDisplayMetrics().density;

        android.widget.ScrollView scroll = new android.widget.ScrollView(context);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F7F6F2"));

        // Dark editorial header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor("#1C1F26"));
        header.setPadding((int) (20 * d), (int) (18 * d), (int) (20 * d), (int) (16 * d));

        TextView tvTitle = new TextView(context);
        tvTitle.setText("全程推荐交通方案对比");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(17f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvSub = new TextView(context);
        tvSub.setText("高德实时路网多方式测算 · 共 " + summary.legs.size() + " 段路程");
        tvSub.setTextColor(Color.parseColor("#F3CFA0"));
        tvSub.setTextSize(12f);
        tvSub.setPadding(0, (int) (4 * d), 0, 0);

        header.addView(tvTitle);
        header.addView(tvSub);
        root.addView(header);

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding((int) (14 * d), (int) (12 * d), (int) (14 * d), (int) (14 * d));

        // 1. Recommended 2-3 Full-Route Plans
        TextView tvSec1 = new TextView(context);
        tvSec1.setText("推荐全程交通方案（耗时与费用对比）");
        tvSec1.setTextColor(Color.parseColor("#181A1F"));
        tvSec1.setTextSize(13f);
        tvSec1.setTypeface(null, android.graphics.Typeface.BOLD);
        tvSec1.setPadding(0, 0, 0, (int) (8 * d));
        body.addView(tvSec1);

        for (int i = 0; i < summary.recommendedOptions.size(); i++) {
            AMapApiService.ModeOption opt = summary.recommendedOptions.get(i);
            LinearLayout optCard = new LinearLayout(context);
            optCard.setOrientation(LinearLayout.VERTICAL);
            optCard.setBackgroundResource(R.drawable.bg_floating_dock);
            optCard.setPadding((int) (14 * d), (int) (11 * d), (int) (14 * d), (int) (11 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = (int) (8 * d);
            optCard.setLayoutParams(lp);

            LinearLayout top = new LinearLayout(context);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvMode = new TextView(context);
            tvMode.setText("方案" + (i + 1) + " · " + opt.modeName);
            tvMode.setTextColor(Color.parseColor("#181A1F"));
            tvMode.setTextSize(14f);
            tvMode.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvTag = new TextView(context);
            tvTag.setText(opt.tag);
            tvTag.setTextColor(Color.parseColor("#C85A32"));
            tvTag.setTextSize(10.5f);
            tvTag.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTag.setBackgroundResource(R.drawable.bg_terracotta_soft_pill);
            tvTag.setPadding((int) (7 * d), (int) (2 * d), (int) (7 * d), (int) (2 * d));
            LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tagLp.setMarginStart((int) (8 * d));

            View sp = new View(context);

            TextView tvDur = new TextView(context);
            tvDur.setText("约 " + AMapApiService.formatMinutes(opt.totalMinutes));
            tvDur.setTextColor(Color.parseColor("#C85A32"));
            tvDur.setTextSize(14f);
            tvDur.setTypeface(null, android.graphics.Typeface.BOLD);

            top.addView(tvMode);
            top.addView(tvTag, tagLp);
            top.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
            top.addView(tvDur);
            optCard.addView(top);

            TextView tvDetail = new TextView(context);
            tvDetail.setText(opt.costText + " · " + opt.detailSummary);
            tvDetail.setTextColor(Color.parseColor("#5A606B"));
            tvDetail.setTextSize(12f);
            tvDetail.setPadding(0, (int) (5 * d), 0, 0);
            optCard.addView(tvDetail);

            body.addView(optCard);
        }

        // 2. Per-Leg Concrete Breakdown
        TextView tvSec2 = new TextView(context);
        tvSec2.setText("分段实测详情");
        tvSec2.setTextColor(Color.parseColor("#181A1F"));
        tvSec2.setTextSize(13f);
        tvSec2.setTypeface(null, android.graphics.Typeface.BOLD);
        tvSec2.setPadding(0, (int) (8 * d), 0, (int) (8 * d));
        body.addView(tvSec2);

        for (int i = 0; i < summary.legs.size(); i++) {
            AMapApiService.LegMultiMode leg = summary.legs.get(i);
            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Color.WHITE);
            card.setPadding((int) (14 * d), (int) (11 * d), (int) (14 * d), (int) (11 * d));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = (int) (8 * d);
            card.setLayoutParams(cardLp);

            TextView tvLegTitle = new TextView(context);
            tvLegTitle.setText("第 " + (i + 1) + " 段：" + leg.fromName + " → " + leg.toName);
            tvLegTitle.setTextColor(Color.parseColor("#181A1F"));
            tvLegTitle.setTextSize(13.5f);
            tvLegTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(tvLegTitle);

            if (leg.transit != null && leg.transit.success) {
                TextView tvT = new TextView(context);
                tvT.setText("• 公交地铁：" + leg.transit.summaryLine);
                tvT.setTextColor(Color.parseColor("#2B6E5B"));
                tvT.setTextSize(12f);
                tvT.setPadding(0, (int) (5 * d), 0, 0);
                card.addView(tvT);
            }
            if (leg.driveMinutes > 0) {
                TextView tvD = new TextView(context);
                tvD.setText(String.format(Locale.CHINA, "• 打车/驾车：约 %s（%.1fkm，打车约¥%d）",
                        AMapApiService.formatMinutes(leg.driveMinutes), leg.driveKm, leg.taxiYuan));
                tvD.setTextColor(Color.parseColor("#5A606B"));
                tvD.setTextSize(12f);
                tvD.setPadding(0, (int) (3 * d), 0, 0);
                card.addView(tvD);
            }
            if (leg.bikeMinutes > 0) {
                TextView tvB = new TextView(context);
                tvB.setText(String.format(Locale.CHINA, "• 骑行：约 %s（%.1fkm）",
                        AMapApiService.formatMinutes(leg.bikeMinutes), leg.bikeKm));
                tvB.setTextColor(Color.parseColor("#5A606B"));
                tvB.setTextSize(12f);
                tvB.setPadding(0, (int) (3 * d), 0, 0);
                card.addView(tvB);
            }
            if (leg.walkMinutes > 0) {
                TextView tvW = new TextView(context);
                tvW.setText(String.format(Locale.CHINA, "• 步行：约 %s（%.1fkm）",
                        AMapApiService.formatMinutes(leg.walkMinutes), leg.walkKm));
                tvW.setTextColor(Color.parseColor("#5A606B"));
                tvW.setTextSize(12f);
                tvW.setPadding(0, (int) (3 * d), 0, 0);
                card.addView(tvW);
            }
            body.addView(card);
        }

        root.addView(body);
        scroll.addView(root);

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setView(scroll)
                .setPositiveButton("知道了", null)
                .show();
    }
}
