package com.travelguide.app.ui.poi;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.FavoritePlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.WeatherInfo;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.ui.profile.FavoritesActivity;
import com.travelguide.app.util.ImageStorageUtil;
import com.travelguide.app.util.UiFeedbackUtil;

import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.Executors;

public class PoiDetailActivity extends AppCompatActivity {

    public static final String EXTRA_POI_ID = "extra_poi_id";

    private PoiItem poi;
    private MaterialButton btnAddMarker;
    private ImageButton btnDetailFavorite;
    private WeatherInfo poiWeather;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_poi_detail);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        long poiId = getIntent().getLongExtra(EXTRA_POI_ID, -1);
        poi = TravelDbHelper.getInstance(this).getPoiById(poiId);
        if (poi == null) {
            Toast.makeText(this, "未找到地点详情", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        TextView tvToolbarTitle = findViewById(R.id.tvToolbarTitle);
        ImageView ivHero = findViewById(R.id.ivDetailHero);
        TextView tvCategory = findViewById(R.id.tvDetailCategory);
        TextView tvName = findViewById(R.id.tvDetailName);
        TextView tvRating = findViewById(R.id.tvDetailRating);
        TextView tvPrice = findViewById(R.id.tvDetailPrice);
        TextView tvOpenHours = findViewById(R.id.tvDetailOpenHours);
        TextView tvTicket = findViewById(R.id.tvDetailTicket);
        TextView tvDuration = findViewById(R.id.tvDetailDuration);
        TextView tvAddress = findViewById(R.id.tvDetailAddress);
        TextView tvCoords = findViewById(R.id.tvDetailCoords);
        TextView tvDesc = findViewById(R.id.tvDetailDescription);
        btnAddMarker = findViewById(R.id.btnAddToMyMarkers);
        btnDetailFavorite = findViewById(R.id.btnDetailFavorite);

        tvToolbarTitle.setText(poi.name);
        ImageStorageUtil.loadImage(this, ivHero, poi.imageResName, R.drawable.bg_photo_placeholder);
        ivHero.setOnClickListener(v -> {
            if (poi.imageResName != null && !poi.imageResName.trim().isEmpty()) {
                UiFeedbackUtil.showFullscreenImageViewer(this, Collections.singletonList(poi.imageResName), 0);
            }
        });

        tvCategory.setText(poi.category);
        tvName.setText(poi.name);
        tvRating.setText(String.format(Locale.CHINA, "%.1f分", poi.rating));
        tvPrice.setText(poi.price);
        tvOpenHours.setText("开放时间：" + poi.openHours);
        tvTicket.setText("门票说明：" + poi.ticketInfo);
        tvDuration.setText(poi.playDuration);
        tvAddress.setText("详细地址：" + poi.address);
        tvCoords.setText(String.format(Locale.CHINA, "GCJ-02 坐标：%.5f, %.5f", poi.latitude, poi.longitude));
        tvDesc.setText(poi.description);

        findViewById(R.id.layoutDetailAddressRow).setOnClickListener(v ->
                UiFeedbackUtil.copyToClipboard(this, "地点地址", poi.name + " " + poi.address, "已复制地址到剪贴板"));

        refreshMarkerButtonState();
        refreshFavoriteButtonState();

        btnDetailFavorite.setOnClickListener(v -> toggleFavorite(v));

        btnAddMarker.setOnClickListener(v -> {
            long uid = SessionManager.getCurrentUserId(this);
            TravelDbHelper db = TravelDbHelper.getInstance(this);
            if (db.hasMarkerWithName(uid, poi.name)) {
                MapMarker removed = db.deleteMarkerByName(uid, poi.name);
                refreshMarkerButtonState();
                Snackbar.make(v, "已从地图标记中移除「" + poi.name + "」", Snackbar.LENGTH_LONG)
                        .setAction("撤销", a -> {
                            if (removed != null) {
                                db.restoreMarkers(Collections.singletonList(removed));
                                refreshMarkerButtonState();
                            }
                        })
                        .show();
                return;
            }
            MapMarker marker = new MapMarker(
                    uid, poi.name, poi.category, poi.latitude, poi.longitude,
                    poi.openHours + " · " + poi.playDuration,
                    MapMarker.SOURCE_POI, poi.id, true, 0
            );
            db.addMarker(marker);
            refreshMarkerButtonState();
            Snackbar.make(v, "已加入我的地图行程", Snackbar.LENGTH_LONG)
                    .setAction("去地图", a -> openOnMap())
                    .show();
        });

        findViewById(R.id.btnGoToMap).setOnClickListener(v -> openOnMap());
        findViewById(R.id.btnExternalNav).setOnClickListener(v ->
                UiFeedbackUtil.openExternalNavigation(this, poi.latitude, poi.longitude, poi.name));

        loadPoiLiveWeather();
    }

    private void toggleFavorite(View anchor) {
        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        if (db.isFavorited(uid, poi.name)) {
            FavoritePlace removed = db.removeFavoriteByName(uid, poi.name);
            refreshFavoriteButtonState();
            Snackbar.make(anchor, "已取消收藏「" + poi.name + "」", Snackbar.LENGTH_LONG)
                    .setAction("撤销", a -> {
                        if (removed != null) {
                            db.addFavorite(removed);
                            refreshFavoriteButtonState();
                        }
                    })
                    .show();
        } else {
            db.addFavorite(FavoritePlace.fromPoi(uid, poi));
            refreshFavoriteButtonState();
            Snackbar.make(anchor, "已收藏「" + poi.name + "」到我的收藏", Snackbar.LENGTH_LONG)
                    .setAction("查看收藏", a -> startActivity(new Intent(this, FavoritesActivity.class)))
                    .show();
        }
    }

    private void loadPoiLiveWeather() {
        View cardWeather = findViewById(R.id.cardPoiWeather);
        ImageView ivWeather = findViewById(R.id.ivPoiWeatherIcon);
        TextView tvMain = findViewById(R.id.tvPoiWeatherMain);
        TextView tvTip = findViewById(R.id.tvPoiWeatherTip);
        if (cardWeather == null || poi == null) return;

        cardWeather.setOnClickListener(v -> {
            if (poiWeather != null && poiWeather.success) {
                UiFeedbackUtil.showWeatherForecastDialog(this, poiWeather, null);
            }
        });

        String amapKey = TravelDbHelper.getInstance(this)
                .getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        Executors.newSingleThreadExecutor().execute(() -> {
            WeatherInfo info = AMapApiService.fetchWeatherByCoordinate(amapKey, poi.latitude, poi.longitude);
            if (!info.success && poi.city != null && !poi.city.isEmpty()) {
                info = AMapApiService.fetchWeatherByCity(amapKey, poi.city);
            }
            final WeatherInfo res = info;
            runOnUiThread(() -> {
                if (!isFinishing() && res != null && res.success) {
                    poiWeather = res;
                    cardWeather.setVisibility(View.VISIBLE);
                    ivWeather.setImageResource(UiFeedbackUtil.getWeatherIconRes(res.weather));
                    tvMain.setText(res.getShortAreaName() + "实况 · " + res.weather + " " + res.temperature + "°C · "
                            + res.windDirection + "风" + res.windPower + "级 · 湿度" + res.humidity + "%");
                    tvTip.setText(res.getTravelAdvice());
                }
            });
        });
    }

    private void openOnMap() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_TARGET_TAB, MainActivity.TAB_MAP);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LAT, poi.latitude);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LNG, poi.longitude);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LABEL, poi.name);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void refreshMarkerButtonState() {
        long uid = SessionManager.getCurrentUserId(this);
        boolean exists = TravelDbHelper.getInstance(this).hasMarkerWithName(uid, poi.name);
        btnAddMarker.setText(exists ? "已标记（点此取消）" : "加入地图标记");
    }

    private void refreshFavoriteButtonState() {
        if (btnDetailFavorite == null || poi == null) return;
        long uid = SessionManager.getCurrentUserId(this);
        boolean fav = TravelDbHelper.getInstance(this).isFavorited(uid, poi.name);
        btnDetailFavorite.setImageResource(fav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
    }
}
