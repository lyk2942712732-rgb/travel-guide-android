package com.travelguide.app.ui.route;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.travelguide.app.R;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.util.ImageStorageUtil;
import com.travelguide.app.util.MapPinFactory;
import com.travelguide.app.util.UiFeedbackUtil;

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared flagship renderer for route itineraries (used by both RoutePlannerActivity and RouteDetailActivity).
 * Renders stops directly into a LinearLayout inside NestedScrollView (eliminating RecyclerView truncation bugs),
 * matches real POI cover photos, and renders a live embedded cartographic route preview map.
 */
public class RouteTimelineRenderer {

    public interface OnStopClickListener {
        void onStopClick(RoutePlan.RouteStop stop);
    }

    public interface CheckInCallback {
        boolean isChecked(int index);
        void onToggleCheck(int index);
    }

    public static void setupRoutePreviewMap(MapView mapView, List<RoutePlan.RouteStop> stops) {
        if (mapView == null || stops == null || stops.isEmpty()) return;
        Context ctx = mapView.getContext();

        OnlineTileSourceBase amapSource = new OnlineTileSourceBase(
                "AMapPreview", 3, 18, 256, ".png",
                new String[]{
                        "https://webrd01.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&",
                        "https://webrd02.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&"
                }) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                        + "x=" + MapTileIndex.getX(pMapTileIndex)
                        + "&y=" + MapTileIndex.getY(pMapTileIndex)
                        + "&z=" + MapTileIndex.getZoom(pMapTileIndex);
            }
        };
        mapView.setTileSource(amapSource);
        mapView.setMultiTouchControls(false);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
        mapView.getOverlays().clear();

        List<GeoPoint> validPts = new ArrayList<>();
        for (RoutePlan.RouteStop s : stops) {
            if (Math.abs(s.latitude) > 0.1 && Math.abs(s.longitude) > 0.1) {
                validPts.add(new GeoPoint(s.latitude, s.longitude));
            }
        }
        if (validPts.isEmpty()) return;

        // Dual-layer terracotta route line
        if (validPts.size() >= 2) {
            Polyline halo = new Polyline(mapView);
            halo.setPoints(validPts);
            halo.getOutlinePaint().setColor(Color.parseColor("#44C85A32"));
            halo.getOutlinePaint().setStrokeWidth(14f);
            halo.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
            halo.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);
            mapView.getOverlays().add(halo);

            Polyline line = new Polyline(mapView);
            line.setPoints(validPts);
            line.getOutlinePaint().setColor(Color.parseColor("#C85A32"));
            line.getOutlinePaint().setStrokeWidth(6f);
            line.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
            line.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);
            mapView.getOverlays().add(line);
        }

        // Numbered labeled pins
        for (int i = 0; i < stops.size(); i++) {
            RoutePlan.RouteStop s = stops.get(i);
            if (Math.abs(s.latitude) <= 0.1 || Math.abs(s.longitude) <= 0.1) continue;
            Marker pin = new Marker(mapView);
            pin.setPosition(new GeoPoint(s.latitude, s.longitude));
            pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            pin.setIcon(MapPinFactory.createLabeledUserPin(ctx, i + 1, s.name, true));
            pin.setTitle((i + 1) + ". " + s.name);
            mapView.getOverlays().add(pin);
        }

        fitPreviewCamera(mapView, validPts);
        mapView.invalidate();
    }

    public static void fitPreviewCamera(MapView mapView, List<GeoPoint> pts) {
        if (mapView == null || pts == null || pts.isEmpty()) return;
        if (pts.size() == 1) {
            mapView.getController().setZoom(13.5);
            mapView.getController().setCenter(pts.get(0));
            return;
        }
        double minLat = 90, maxLat = -90, minLng = 180, maxLng = -180;
        for (GeoPoint p : pts) {
            minLat = Math.min(minLat, p.getLatitude());
            maxLat = Math.max(maxLat, p.getLatitude());
            minLng = Math.min(minLng, p.getLongitude());
            maxLng = Math.max(maxLng, p.getLongitude());
        }
        double centerLat = (minLat + maxLat) / 2.0;
        double centerLng = (minLng + maxLng) / 2.0;
        double span = Math.max((maxLat - minLat) * 2.4, (maxLng - minLng) * 1.35);

        double zoom;
        if (span < 0.02) zoom = 13.8;
        else if (span < 0.06) zoom = 12.6;
        else if (span < 0.16) zoom = 11.4;
        else if (span < 0.35) zoom = 10.4;
        else if (span < 1.0) zoom = 9.0;
        else if (span < 3.0) zoom = 7.4;
        else if (span < 8.0) zoom = 5.8;
        else zoom = 4.4;

        // Slight southward shift so pins stay above bottom dark title scrim
        double degOffset = (260.0 / Math.pow(2.0, zoom)) * 0.14;
        mapView.getController().setZoom(zoom);
        mapView.getController().setCenter(new GeoPoint(centerLat - degOffset, centerLng));
    }

    public static void renderTimeline(Context ctx, LinearLayout container,
                                      List<RoutePlan.RouteStop> stops,
                                      OnStopClickListener clickListener) {
        renderTimeline(ctx, container, stops, clickListener, null);
    }

    public static void renderTimeline(Context ctx, LinearLayout container,
                                      List<RoutePlan.RouteStop> stops,
                                      OnStopClickListener clickListener,
                                      CheckInCallback checkInCallback) {
        if (container == null) return;
        container.removeAllViews();
        if (stops == null || stops.isEmpty()) return;

        // Build fast lookup map of POI names -> photo URLs from local catalog
        Map<String, String> photoByName = new HashMap<>();
        List<PoiItem> catalog = TravelDbHelper.getInstance(ctx).getPois("全国", "全部", "");
        for (PoiItem p : catalog) {
            if (!TextUtils.isEmpty(p.imageResName)) {
                photoByName.put(p.name, p.imageResName);
            }
        }

        LayoutInflater inflater = LayoutInflater.from(ctx);
        int lastDay = -1;

        for (int i = 0; i < stops.size(); i++) {
            final int stopIdx = i;
            RoutePlan.RouteStop s = stops.get(i);
            View row = inflater.inflate(R.layout.item_route_timeline, container, false);

            View layoutDayHeader = row.findViewById(R.id.layoutDayHeader);
            TextView tvDayBadge = row.findViewById(R.id.tvDayBadge);
            View viewLineTop = row.findViewById(R.id.viewLineTop);
            View viewLineBottom = row.findViewById(R.id.viewLineBottom);
            TextView tvOrder = row.findViewById(R.id.tvTimelineOrder);
            TextView tvTransit = row.findViewById(R.id.tvTimelineTransit);
            TextView tvSlot = row.findViewById(R.id.tvTimelineSlot);
            TextView tvDuration = row.findViewById(R.id.tvTimelineDuration);
            TextView tvCategory = row.findViewById(R.id.tvTimelineCategory);
            TextView tvName = row.findViewById(R.id.tvTimelineName);
            TextView tvAdvice = row.findViewById(R.id.tvTimelineAdvice);
            View cardThumb = row.findViewById(R.id.cardStopThumb);
            ImageView ivThumb = row.findViewById(R.id.ivTimelineThumb);
            View cardStop = row.findViewById(R.id.cardTimelineStop);
            View layoutStopFooter = row.findViewById(R.id.layoutStopFooter);
            TextView btnCheckIn = row.findViewById(R.id.btnStopCheckIn);
            View btnNavigate = row.findViewById(R.id.btnStopNavigate);

            int day = Math.max(1, s.day);
            if (day != lastDay) {
                layoutDayHeader.setVisibility(View.VISIBLE);
                tvDayBadge.setText("DAY " + day);
                lastDay = day;
            } else {
                layoutDayHeader.setVisibility(View.GONE);
            }

            tvOrder.setText(String.valueOf(s.order > 0 ? s.order : (i + 1)));
            viewLineTop.setVisibility(i == 0 ? View.INVISIBLE : View.VISIBLE);
            viewLineBottom.setVisibility(i == stops.size() - 1 ? View.INVISIBLE : View.VISIBLE);

            String transit = sanitizeTransit(s.transitFromPrev, i == 0);
            if (TextUtils.isEmpty(transit)) {
                tvTransit.setVisibility(View.GONE);
            } else {
                tvTransit.setVisibility(View.VISIBLE);
                tvTransit.setText((i == 0 ? "出发 · " : "接驳 · ") + transit);
            }

            tvSlot.setText(TextUtils.isEmpty(s.timeSlot) ? "弹性时段" : s.timeSlot);
            tvDuration.setText(TextUtils.isEmpty(s.stayDuration) ? "" : ("停留 " + s.stayDuration));
            tvName.setText(s.name);
            tvAdvice.setText(s.advice);
            tvCategory.setText(TextUtils.isEmpty(s.category) ? "景点" : s.category);

            GradientDrawable badge = new GradientDrawable();
            badge.setCornerRadius(14f);
            badge.setColor(MapPinFactory.getCategoryColor(s.category));
            tvCategory.setBackground(badge);

            // Match real POI cover photo if available
            String photoUrl = findBestPhotoUrl(s.name, photoByName);
            if (!TextUtils.isEmpty(photoUrl)) {
                cardThumb.setVisibility(View.VISIBLE);
                ImageStorageUtil.loadImage(ctx, ivThumb, photoUrl, R.drawable.bg_photo_placeholder);
                cardThumb.setOnClickListener(v ->
                        UiFeedbackUtil.showFullscreenImageViewer(ctx, java.util.Collections.singletonList(photoUrl), 0));
            } else {
                cardThumb.setVisibility(View.GONE);
            }

            // Optional trip companion check-in toggle
            if (checkInCallback != null) {
                btnCheckIn.setVisibility(View.VISIBLE);
                boolean visited = checkInCallback.isChecked(stopIdx);
                styleCheckInButton(btnCheckIn, tvOrder, visited);
                btnCheckIn.setOnClickListener(v -> {
                    checkInCallback.onToggleCheck(stopIdx);
                    boolean nowVisited = checkInCallback.isChecked(stopIdx);
                    styleCheckInButton(btnCheckIn, tvOrder, nowVisited);
                });
            } else {
                btnCheckIn.setVisibility(View.GONE);
            }

            // Per-stop one-tap external map navigation
            boolean hasCoord = Math.abs(s.latitude) > 0.1 && Math.abs(s.longitude) > 0.1;
            btnNavigate.setVisibility(hasCoord ? View.VISIBLE : View.GONE);
            if (hasCoord) {
                btnNavigate.setOnClickListener(v ->
                        UiFeedbackUtil.openExternalNavigation(ctx, s.latitude, s.longitude, s.name));
            }
            layoutStopFooter.setVisibility((hasCoord || checkInCallback != null) ? View.VISIBLE : View.GONE);

            if (clickListener != null) {
                cardStop.setOnClickListener(v -> clickListener.onStopClick(s));
            }

            container.addView(row);
        }
    }

    private static void styleCheckInButton(TextView btnCheckIn, TextView tvOrder, boolean visited) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(24f);
        if (visited) {
            bg.setColor(Color.parseColor("#EAF3F0"));
            btnCheckIn.setText("✓ 已打卡");
            btnCheckIn.setTextColor(Color.parseColor("#2B6E5B"));
            tvOrder.setAlpha(0.55f);
        } else {
            bg.setColor(Color.parseColor("#F1EFEA"));
            btnCheckIn.setText("○ 打卡");
            btnCheckIn.setTextColor(Color.parseColor("#5A606B"));
            tvOrder.setAlpha(1.0f);
        }
        btnCheckIn.setBackground(bg);
    }

    public static String compactStatValue(String raw, String fallback) {
        if (TextUtils.isEmpty(raw)) return fallback;
        String s = raw.trim();
        int idx = s.indexOf('（');
        if (idx > 2) s = s.substring(0, idx).trim();
        int idx2 = s.indexOf('(');
        if (idx2 > 2) s = s.substring(0, idx2).trim();
        return s.isEmpty() ? fallback : s;
    }

    private static String sanitizeTransit(String raw, boolean isFirst) {
        if (raw == null) return isFirst ? "集合前往首站" : "";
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
        return s;
    }

    private static String findBestPhotoUrl(String stopName, Map<String, String> photoByName) {
        if (TextUtils.isEmpty(stopName)) return null;
        if (photoByName.containsKey(stopName)) return photoByName.get(stopName);
        for (Map.Entry<String, String> e : photoByName.entrySet()) {
            String key = e.getKey();
            if (stopName.contains(key) || key.contains(stopName)) {
                return e.getValue();
            }
        }
        return null;
    }
}
