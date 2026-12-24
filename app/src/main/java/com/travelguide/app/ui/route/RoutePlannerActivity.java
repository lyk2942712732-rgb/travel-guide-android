package com.travelguide.app.ui.route;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.model.SavedRoute;
import com.travelguide.app.model.WeatherInfo;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.service.LlmRouteService;
import com.travelguide.app.service.LocalRouteGenerator;
import com.travelguide.app.ui.profile.AiConfigActivity;
import com.travelguide.app.util.UiFeedbackUtil;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class RoutePlannerActivity extends AppCompatActivity {

    private NestedScrollView scrollView;
    private RouteOrderAdapter orderAdapter;
    private LinearLayout llRouteTimeline;
    private MapView mapRoutePreview;

    private View cardSetupSummary, layoutSetupPanel;
    private TextView tvSetupCompactText, tvLoadingStage, tvLoadingTimer;
    private ChipGroup cgTransport, cgPace, cgTheme, cgDays;
    private EditText etStartTime, etExtraPref;
    private MaterialButton btnGenerate;
    private View layoutLoading, layoutResult, layoutBottomActions, cardRouteWeather, cardRouteTransportOptions;
    private LinearLayout llRouteTransportOptions;
    private ImageView ivRouteWeatherIcon;
    private TextView tvRouteWeatherMain, tvRouteWeatherTip;
    private TextView tvEngineNotice, tvResultTitle, tvMetricDistance, tvMetricDuration, tvMetricBudget;
    private TextView tvResultSummary, tvStopsTotalBadge, tvResultTips;

    private List<MapMarker> selectedMarkers = new ArrayList<>();
    private RoutePlan currentPlan;
    private WeatherInfo destinationWeather;
    private AMapApiService.RouteTransportSummary transportSummary;
    private LocalRouteGenerator.RoutePreference lastPref;

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger generationSeq = new AtomicInteger(0);
    private int elapsedSec = 0;
    private String activeModelName = "deepseek-flash";
    private boolean isGenerating = false;

    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            if (!isGenerating) return;
            elapsedSec++;
            tvLoadingTimer.setText("已耗时 " + elapsedSec + " 秒");
            if (elapsedSec < 4) {
                tvLoadingStage.setText("步骤 1/3 · 分析点位顺序与地理跨度...");
            } else if (elapsedSec < 12) {
                tvLoadingStage.setText("步骤 2/3 · 正在调用 " + activeModelName + " 编排分时段行程...");
            } else {
                tvLoadingStage.setText("步骤 3/3 · 正在完善交通接驳与游玩建议...");
            }
            timerHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_route_planner);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnOpenAiConfig).setOnClickListener(v ->
                startActivity(new Intent(this, AiConfigActivity.class)));
        findViewById(R.id.btnViewSavedRoutes).setOnClickListener(v ->
                startActivity(new Intent(this, SavedRoutesActivity.class)));

        scrollView = findViewById(R.id.scrollRoutePlanner);
        cardSetupSummary = findViewById(R.id.cardSetupSummary);
        layoutSetupPanel = findViewById(R.id.layoutSetupPanel);
        tvSetupCompactText = findViewById(R.id.tvSetupCompactText);
        tvLoadingStage = findViewById(R.id.tvLoadingStage);
        tvLoadingTimer = findViewById(R.id.tvLoadingTimer);

        cgTransport = findViewById(R.id.cgTransport);
        cgPace = findViewById(R.id.cgPace);
        cgTheme = findViewById(R.id.cgTheme);
        cgDays = findViewById(R.id.cgDays);
        etStartTime = findViewById(R.id.etStartTime);
        etExtraPref = findViewById(R.id.etExtraPreference);
        setupStartTimePicker();
        setupQuickPromptTags(findViewById(R.id.llPromptQuickTags));
        btnGenerate = findViewById(R.id.btnGenerateRoute);
        layoutLoading = findViewById(R.id.layoutLoading);
        layoutResult = findViewById(R.id.layoutRouteResult);
        layoutBottomActions = findViewById(R.id.layoutBottomRouteActions);

        mapRoutePreview = findViewById(R.id.mapRoutePreview);
        cardRouteWeather = findViewById(R.id.cardRouteWeather);
        ivRouteWeatherIcon = findViewById(R.id.ivRouteWeatherIcon);
        tvRouteWeatherMain = findViewById(R.id.tvRouteWeatherMain);
        tvRouteWeatherTip = findViewById(R.id.tvRouteWeatherTip);
        cardRouteWeather.setOnClickListener(v -> {
            if (destinationWeather != null && destinationWeather.success) {
                UiFeedbackUtil.showWeatherForecastDialog(this, destinationWeather, null);
            }
        });
        cardRouteTransportOptions = findViewById(R.id.cardRouteTransportOptions);
        llRouteTransportOptions = findViewById(R.id.llRouteTransportOptions);
        findViewById(R.id.btnViewFullTransportDetails).setOnClickListener(v -> {
            if (transportSummary != null && !transportSummary.legs.isEmpty()) {
                UiFeedbackUtil.showMultiModeTransportDialog(this, transportSummary);
            }
        });
        tvEngineNotice = findViewById(R.id.tvEngineNotice);
        tvResultTitle = findViewById(R.id.tvResultTitle);
        tvMetricDistance = findViewById(R.id.tvMetricDistance);
        tvMetricDuration = findViewById(R.id.tvMetricDuration);
        tvMetricBudget = findViewById(R.id.tvMetricBudget);
        tvResultSummary = findViewById(R.id.tvResultSummary);
        tvStopsTotalBadge = findViewById(R.id.tvStopsTotalBadge);
        llRouteTimeline = findViewById(R.id.llRouteTimeline);
        tvResultTips = findViewById(R.id.tvResultTips);

        cardSetupSummary.setOnClickListener(v -> setSetupCollapsed(false));
        findViewById(R.id.btnResetPreviewMap).setOnClickListener(v -> {
            if (currentPlan != null) {
                RouteTimelineRenderer.setupRoutePreviewMap(mapRoutePreview, currentPlan.stops);
            }
        });

        RecyclerView rvOrder = findViewById(R.id.rvRouteOrder);
        rvOrder.setLayoutManager(new LinearLayoutManager(this));
        orderAdapter = new RouteOrderAdapter(newOrder -> {
            selectedMarkers = newOrder;
            persistOrderChange(newOrder);
            Toast.makeText(this, "点位顺序已调整，点击生成路线即可更新", Toast.LENGTH_SHORT).show();
        });
        rvOrder.setAdapter(orderAdapter);

        long uid = SessionManager.getCurrentUserId(this);
        selectedMarkers = TravelDbHelper.getInstance(this).getSelectedMarkersForUser(uid);
        if (selectedMarkers.isEmpty()) {
            Toast.makeText(this, "请先在地图页勾选至少 1 个标记点", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        orderAdapter.setItems(selectedMarkers);

        btnGenerate.setOnClickListener(v -> startRouteGeneration());
        findViewById(R.id.btnCancelGeneration).setOnClickListener(v -> cancelOngoingGeneration());
        findViewById(R.id.btnRegenerateRoute).setOnClickListener(v -> startRouteGeneration());
        findViewById(R.id.btnSaveRoutePlan).setOnClickListener(v -> showSaveRouteDialog());
        findViewById(R.id.btnCopyRoute).setOnClickListener(v -> copyRouteToClipboard());
        tvEngineNotice.setOnClickListener(v ->
                startActivity(new Intent(this, AiConfigActivity.class)));

        startRouteGeneration();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapRoutePreview != null) mapRoutePreview.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapRoutePreview != null) mapRoutePreview.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isGenerating = false;
        timerHandler.removeCallbacks(timerTick);
    }

    private void setSetupCollapsed(boolean collapsed) {
        layoutSetupPanel.setVisibility(collapsed ? View.GONE : View.VISIBLE);
        cardSetupSummary.setVisibility(collapsed ? View.VISIBLE : View.GONE);
        if (collapsed && lastPref != null) {
            tvSetupCompactText.setText(selectedMarkers.size() + " 站 · " + lastPref.toSummary());
        }
        if (!collapsed) {
            scrollView.post(() -> scrollView.smoothScrollTo(0, 0));
        }
    }

    private void persistOrderChange(List<MapMarker> reorderedSelected) {
        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        List<MapMarker> allMarkers = db.getMarkersForUser(uid);
        List<MapMarker> merged = new ArrayList<>(reorderedSelected);
        for (MapMarker m : allMarkers) {
            boolean inSelected = false;
            for (MapMarker s : reorderedSelected) {
                if (s.id == m.id) {
                    inSelected = true;
                    break;
                }
            }
            if (!inSelected) merged.add(m);
        }
        db.updateMarkersOrder(merged);
    }

    private LocalRouteGenerator.RoutePreference readPreferences() {
        LocalRouteGenerator.RoutePreference pref = new LocalRouteGenerator.RoutePreference();

        int tId = cgTransport.getCheckedChipId();
        if (tId == R.id.chipWalk) pref.transportMode = "步行慢游";
        else if (tId == R.id.chipTaxi) pref.transportMode = "打车/自驾";
        else pref.transportMode = "公共交通(地铁/公交)";

        int pId = cgPace.getCheckedChipId();
        if (pId == R.id.chipPaceRelax) pref.pace = "轻松休闲";
        else if (pId == R.id.chipPaceFast) pref.pace = "紧凑打卡";
        else pref.pace = "经典适中";

        int thId = cgTheme.getCheckedChipId();
        if (thId == R.id.chipThemeFood) pref.theme = "美食寻味";
        else if (thId == R.id.chipThemePhoto) pref.theme = "亲子/摄影";
        else pref.theme = "文化打卡";

        int dId = cgDays.getCheckedChipId();
        if (dId == R.id.chipDay2) pref.days = 2;
        else if (dId == R.id.chipDay3) pref.days = 3;
        else pref.days = 1;

        String startTime = etStartTime.getText() == null ? "09:00" : etStartTime.getText().toString().trim();
        pref.startTime = startTime.isEmpty() ? "09:00" : startTime;
        pref.extraNote = etExtraPref.getText() == null ? "" : etExtraPref.getText().toString().trim();
        return pref;
    }

    private void cancelOngoingGeneration() {
        generationSeq.incrementAndGet();
        isGenerating = false;
        timerHandler.removeCallbacks(timerTick);
        btnGenerate.setEnabled(true);
        layoutLoading.setVisibility(View.GONE);
        setSetupCollapsed(false);
        if (currentPlan != null) {
            layoutResult.setVisibility(View.VISIBLE);
            layoutBottomActions.setVisibility(View.VISIBLE);
        }
        Toast.makeText(this, "已中断规划，可调整偏好后重新生成", Toast.LENGTH_SHORT).show();
    }

    private void startRouteGeneration() {
        List<MapMarker> markersSnapshot = orderAdapter.getItems();
        if (markersSnapshot.isEmpty()) {
            Toast.makeText(this, "没有可用于规划的标记点", Toast.LENGTH_SHORT).show();
            return;
        }

        final int seq = generationSeq.incrementAndGet();
        lastPref = readPreferences();
        setSetupCollapsed(true);

        btnGenerate.setEnabled(false);
        layoutLoading.setVisibility(View.VISIBLE);
        layoutResult.setVisibility(View.GONE);
        layoutBottomActions.setVisibility(View.GONE);

        TravelDbHelper db = TravelDbHelper.getInstance(this);
        LlmRouteService.LlmConfig config = new LlmRouteService.LlmConfig();
        config.baseUrl = db.getSetting("ai_base_url", "https://api.deepseek.com/v1/chat/completions");
        config.apiKey = db.getSetting("ai_api_key", "");
        config.model = db.getSetting("ai_model", "deepseek-flash");
        config.protocol = db.getSetting("ai_protocol", LlmRouteService.PROTOCOL_OPENAI);
        String amapKey = db.getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);

        String protoLabel = config.isAnthropic() ? "Anthropic" : "OpenAI";
        activeModelName = TextUtils.isEmpty(config.apiKey) ? "本地规则引擎" : (protoLabel + " · " + config.model);
        elapsedSec = 0;
        isGenerating = true;
        tvLoadingStage.setText("步骤 1/3 · 获取实时天气与高德全交通方案...");
        tvLoadingTimer.setText("已耗时 0 秒");
        timerHandler.removeCallbacks(timerTick);
        timerHandler.postDelayed(timerTick, 1000);

        final LocalRouteGenerator.RoutePreference prefSnap = lastPref;
        Executors.newSingleThreadExecutor().execute(() -> {
            // 1. Fetch live destination weather & 4-day forecast
            MapMarker firstStop = markersSnapshot.get(0);
            WeatherInfo w = AMapApiService.fetchWeatherByCoordinate(amapKey, firstStop.latitude, firstStop.longitude);
            if (seq != generationSeq.get()) return;
            if (w != null && w.success) {
                prefSnap.weatherContext = w.toPromptContext();
            }
            // 2. Fetch real Gaode multi-mode transport (driving/taxi, transit, cycling, walking) for all legs
            AMapApiService.RouteTransportSummary ts = null;
            if (markersSnapshot.size() >= 2) {
                ts = AMapApiService.queryMultiModeRouteTransport(amapKey, markersSnapshot);
                if (seq != generationSeq.get()) return;
                if (ts != null && !ts.legs.isEmpty()) {
                    prefSnap.realTransitContext = ts.toAiPromptContext();
                }
            }
            final AMapApiService.RouteTransportSummary finalTs = ts;
            RoutePlan plan = LlmRouteService.generateRouteWithFallback(markersSnapshot, prefSnap, config, amapKey);
            if (seq != generationSeq.get()) return;
            runOnUiThread(() -> {
                if (seq != generationSeq.get() || isFinishing()) return;
                isGenerating = false;
                timerHandler.removeCallbacks(timerTick);
                btnGenerate.setEnabled(true);
                layoutLoading.setVisibility(View.GONE);
                destinationWeather = w;
                transportSummary = finalTs;
                displayRoutePlan(plan);
            });
        });
    }

    private void displayRoutePlan(RoutePlan plan) {
        currentPlan = plan;
        layoutResult.setVisibility(View.VISIBLE);
        layoutBottomActions.setVisibility(View.VISIBLE);

        if (destinationWeather != null && destinationWeather.success && cardRouteWeather != null) {
            cardRouteWeather.setVisibility(View.VISIBLE);
            ivRouteWeatherIcon.setImageResource(UiFeedbackUtil.getWeatherIconRes(destinationWeather.weather));
            tvRouteWeatherMain.setText(destinationWeather.getShortAreaName() + "实况 · "
                    + destinationWeather.weather + " " + destinationWeather.temperature + "°C · 已结合天气规划");
            tvRouteWeatherTip.setText(destinationWeather.getTravelAdvice());
        } else if (cardRouteWeather != null) {
            cardRouteWeather.setVisibility(View.GONE);
        }

        renderFullRouteTransportOptions();

        // Concise engine badge on map hero
        if (RoutePlan.ENGINE_AI.equals(plan.engineType)) {
            tvEngineNotice.setText("AI 实时规划 · " + activeModelName);
        } else {
            tvEngineNotice.setText("智能规则引擎 · 点此配置 AI");
        }

        tvResultTitle.setText(plan.title);
        tvMetricDistance.setText(RouteTimelineRenderer.compactStatValue(plan.totalDistanceText, "按序测算"));
        tvMetricDuration.setText(RouteTimelineRenderer.compactStatValue(plan.totalDurationText, "全天"));
        tvMetricBudget.setText(RouteTimelineRenderer.compactStatValue(plan.estimatedBudget, "丰俭由人"));
        tvResultSummary.setText(plan.summary);
        tvStopsTotalBadge.setText("共 " + plan.stops.size() + " 站 · 点击卡片定位地图");

        // Render live embedded route preview map
        RouteTimelineRenderer.setupRoutePreviewMap(mapRoutePreview, plan.stops);

        // Render ALL stops cleanly into LinearLayout (immune to RecyclerView-in-ScrollView truncation!)
        RouteTimelineRenderer.renderTimeline(this, llRouteTimeline, plan.stops, stop -> {
            if (Math.abs(stop.latitude) > 0.1 && Math.abs(stop.longitude) > 0.1) {
                scrollView.smoothScrollTo(0, 0);
                mapRoutePreview.getController().setZoom(14.0);
                mapRoutePreview.getController().animateTo(new GeoPoint(stop.latitude, stop.longitude));
                Toast.makeText(this, "已定位第 " + stop.order + " 站：" + stop.name, Toast.LENGTH_SHORT).show();
            }
        });

        StringBuilder tipsBuilder = new StringBuilder();
        for (int i = 0; i < plan.tips.size(); i++) {
            if (i > 0) tipsBuilder.append("\n");
            tipsBuilder.append(i + 1).append(". ").append(plan.tips.get(i));
        }
        tvResultTips.setText(tipsBuilder.toString());

        scrollView.post(() -> scrollView.smoothScrollTo(0, 0));
    }

    private void setupStartTimePicker() {
        etStartTime.setOnClickListener(v -> {
            int hour = 9, minute = 0;
            String cur = etStartTime.getText() == null ? "09:00" : etStartTime.getText().toString().trim();
            try {
                String[] parts = cur.split(":");
                if (parts.length == 2) {
                    hour = Integer.parseInt(parts[0]);
                    minute = Integer.parseInt(parts[1]);
                }
            } catch (Exception ignored) {
            }
            new TimePickerDialog(this, (view, h, m) ->
                    etStartTime.setText(String.format(java.util.Locale.US, "%02d:%02d", h, m)),
                    hour, minute, true).show();
        });
    }

    private void setupQuickPromptTags(LinearLayout container) {
        if (container == null) return;
        String[] quickTags = {"避开高峰", "看日落", "适合拍照", "带老人小孩", "地道老字号", "室内避雨"};
        float d = getResources().getDisplayMetrics().density;
        for (String tag : quickTags) {
            TextView tv = new TextView(this);
            tv.setText("+ " + tag);
            tv.setTextSize(11.5f);
            tv.setTextColor(getResources().getColor(R.color.text_secondary));
            tv.setBackgroundResource(R.drawable.bg_badge_rounded);
            tv.setPadding((int) (10 * d), (int) (5 * d), (int) (10 * d), (int) (5 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd((int) (6 * d));
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> {
                String cur = etExtraPref.getText() == null ? "" : etExtraPref.getText().toString().trim();
                if (cur.contains(tag)) return;
                etExtraPref.setText(cur.isEmpty() ? tag : (cur + "、" + tag));
                etExtraPref.setSelection(etExtraPref.getText().length());
            });
            container.addView(tv);
        }
    }

    private void renderFullRouteTransportOptions() {
        if (cardRouteTransportOptions == null || llRouteTransportOptions == null) return;
        llRouteTransportOptions.removeAllViews();
        if (transportSummary == null || transportSummary.recommendedOptions.isEmpty()) {
            cardRouteTransportOptions.setVisibility(View.GONE);
            return;
        }
        cardRouteTransportOptions.setVisibility(View.VISIBLE);
        float d = getResources().getDisplayMetrics().density;
        int count = Math.min(3, transportSummary.recommendedOptions.size());
        for (int i = 0; i < count; i++) {
            AMapApiService.ModeOption opt = transportSummary.recommendedOptions.get(i);
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setBackgroundResource(R.drawable.bg_input_rounded);
            tile.setPadding((int) (10 * d), (int) (10 * d), (int) (10 * d), (int) (10 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < count - 1) lp.setMarginEnd((int) (7 * d));
            tile.setLayoutParams(lp);
            tile.setOnClickListener(v -> UiFeedbackUtil.showMultiModeTransportDialog(this, transportSummary));

            TextView tvTag = new TextView(this);
            tvTag.setText(opt.tag);
            tvTag.setTextColor(getResources().getColor(R.color.accent));
            tvTag.setTextSize(10f);
            tvTag.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvMode = new TextView(this);
            tvMode.setText(opt.modeName);
            tvMode.setTextColor(getResources().getColor(R.color.text_primary));
            tvMode.setTextSize(13f);
            tvMode.setTypeface(null, android.graphics.Typeface.BOLD);
            tvMode.setPadding(0, (int) (2 * d), 0, 0);

            TextView tvDur = new TextView(this);
            tvDur.setText(AMapApiService.formatMinutes(opt.totalMinutes));
            tvDur.setTextColor(getResources().getColor(R.color.cat_attraction));
            tvDur.setTextSize(14f);
            tvDur.setTypeface(null, android.graphics.Typeface.BOLD);
            tvDur.setPadding(0, (int) (5 * d), 0, 0);

            TextView tvCost = new TextView(this);
            tvCost.setText(opt.costText);
            tvCost.setTextColor(getResources().getColor(R.color.text_hint));
            tvCost.setTextSize(10.5f);
            tvCost.setMaxLines(1);
            tvCost.setEllipsize(TextUtils.TruncateAt.END);
            tvCost.setPadding(0, (int) (2 * d), 0, 0);

            tile.addView(tvTag);
            tile.addView(tvMode);
            tile.addView(tvDur);
            tile.addView(tvCost);
            llRouteTransportOptions.addView(tile);
        }
    }

    private void copyRouteToClipboard() {
        if (currentPlan == null) return;
        UiFeedbackUtil.copyToClipboard(this, "旅游路线",
                UiFeedbackUtil.formatRouteShareText(currentPlan),
                "已复制完整行程文本，可直接粘贴分享");
    }

    private void showSaveRouteDialog() {
        if (currentPlan == null) return;

        EditText etTitle = new EditText(this);
        etTitle.setText(currentPlan.title);
        etTitle.setSingleLine(true);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(etTitle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("保存为我的行程")
                .setMessage("保存后可在「我的 - 已保存行程」中随时查阅。")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String title = etTitle.getText().toString().trim();
                    if (TextUtils.isEmpty(title)) title = currentPlan.title;
                    currentPlan.title = title;

                    StringBuilder stopsSb = new StringBuilder();
                    for (int i = 0; i < currentPlan.stops.size(); i++) {
                        if (i > 0) stopsSb.append(" → ");
                        stopsSb.append(currentPlan.stops.get(i).name);
                    }

                    SavedRoute saved = new SavedRoute();
                    saved.userId = SessionManager.getCurrentUserId(this);
                    saved.title = title;
                    saved.preferencesSummary = lastPref != null ? lastPref.toSummary() : "";
                    saved.stopsSummary = stopsSb.toString();
                    saved.planJson = currentPlan.toJson().toString();
                    saved.engineType = currentPlan.engineType;

                    TravelDbHelper.getInstance(this).saveRoute(saved);
                    Toast.makeText(this, "行程已保存到本地", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
