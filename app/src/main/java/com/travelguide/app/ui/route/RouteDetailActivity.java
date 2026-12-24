package com.travelguide.app.ui.route;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import com.travelguide.app.R;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.model.SavedRoute;
import com.travelguide.app.util.UiFeedbackUtil;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class RouteDetailActivity extends AppCompatActivity {

    public static final String EXTRA_SAVED_ROUTE_ID = "extra_saved_route_id";
    private MapView mapPreview;
    private long routeId;
    private int totalStops;
    private Set<String> checkedIndices = new HashSet<>();
    private TextView tvCheckInProgress;
    private ProgressBar progressCheckIn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route_detail);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        routeId = getIntent().getLongExtra(EXTRA_SAVED_ROUTE_ID, -1);
        SavedRoute saved = TravelDbHelper.getInstance(this).getSavedRouteById(routeId);
        if (saved == null) {
            Toast.makeText(this, "未找到该行程记录", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        RoutePlan plan = saved.getRoutePlan();
        totalStops = plan.stops.size();
        loadCheckInState();

        findViewById(R.id.btnDetailCopyRoute).setOnClickListener(v ->
                UiFeedbackUtil.copyToClipboard(this, "已存行程",
                        UiFeedbackUtil.formatRouteShareText(plan),
                        "已复制完整行程文本，可直接粘贴分享"));

        NestedScrollView scrollView = findViewById(R.id.scrollDetailRoute);
        mapPreview = findViewById(R.id.mapDetailRoutePreview);
        TextView tvTitle = findViewById(R.id.tvDetailRouteTitle);
        TextView tvPrefs = findViewById(R.id.tvDetailRoutePrefs);
        TextView tvDist = findViewById(R.id.tvDetailMetricDistance);
        TextView tvDur = findViewById(R.id.tvDetailMetricDuration);
        TextView tvBud = findViewById(R.id.tvDetailMetricBudget);
        TextView tvSummary = findViewById(R.id.tvDetailRouteSummary);
        TextView tvTips = findViewById(R.id.tvDetailRouteTips);
        tvCheckInProgress = findViewById(R.id.tvCheckInProgress);
        progressCheckIn = findViewById(R.id.progressCheckIn);
        LinearLayout llTimeline = findViewById(R.id.llDetailRouteTimeline);

        tvTitle.setText(saved.title);
        tvPrefs.setText(saved.engineType + " · " + saved.preferencesSummary);
        tvDist.setText(RouteTimelineRenderer.compactStatValue(plan.totalDistanceText, "按序测算"));
        tvDur.setText(RouteTimelineRenderer.compactStatValue(plan.totalDurationText, "全天"));
        tvBud.setText(RouteTimelineRenderer.compactStatValue(plan.estimatedBudget, "丰俭由人"));
        tvSummary.setText(plan.summary);
        updateCheckInProgressUi();

        RouteTimelineRenderer.setupRoutePreviewMap(mapPreview, plan.stops);
        RouteTimelineRenderer.renderTimeline(this, llTimeline, plan.stops, stop -> {
            if (Math.abs(stop.latitude) > 0.1 && Math.abs(stop.longitude) > 0.1) {
                scrollView.smoothScrollTo(0, 0);
                mapPreview.getController().setZoom(14.0);
                mapPreview.getController().animateTo(new GeoPoint(stop.latitude, stop.longitude));
            }
        }, new RouteTimelineRenderer.CheckInCallback() {
            @Override
            public boolean isChecked(int index) {
                return checkedIndices.contains(String.valueOf(index));
            }

            @Override
            public void onToggleCheck(int index) {
                String key = String.valueOf(index);
                if (checkedIndices.contains(key)) {
                    checkedIndices.remove(key);
                } else {
                    checkedIndices.add(key);
                }
                saveCheckInState();
                updateCheckInProgressUi();
                if (totalStops > 0 && checkedIndices.size() == totalStops) {
                    Toast.makeText(RouteDetailActivity.this, "全部站点打卡完成，旅途愉快！", Toast.LENGTH_SHORT).show();
                }
            }
        });

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < plan.tips.size(); i++) {
            if (i > 0) sb.append("\n");
            sb.append(i + 1).append(". ").append(plan.tips.get(i));
        }
        tvTips.setText(sb.toString());
    }

    private void loadCheckInState() {
        SharedPreferences sp = getSharedPreferences("trip_checkins", MODE_PRIVATE);
        Set<String> stored = sp.getStringSet("route_" + routeId, null);
        checkedIndices = stored == null ? new HashSet<>() : new HashSet<>(stored);
    }

    private void saveCheckInState() {
        SharedPreferences sp = getSharedPreferences("trip_checkins", MODE_PRIVATE);
        sp.edit().putStringSet("route_" + routeId, new HashSet<>(checkedIndices)).apply();
    }

    private void updateCheckInProgressUi() {
        int done = checkedIndices.size();
        if (tvCheckInProgress != null) {
            if (totalStops > 0 && done >= totalStops) {
                tvCheckInProgress.setText("已全部打卡 (" + done + "/" + totalStops + ")");
            } else {
                tvCheckInProgress.setText(String.format(Locale.CHINA, "已打卡 %d/%d 站", done, totalStops));
            }
        }
        if (progressCheckIn != null) {
            int pct = totalStops <= 0 ? 0 : (done * 100 / totalStops);
            progressCheckIn.setProgress(pct);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapPreview != null) mapPreview.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapPreview != null) mapPreview.onPause();
    }
}
