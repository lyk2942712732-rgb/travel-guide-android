package com.travelguide.app.ui.route;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.model.SavedRoute;
import com.travelguide.app.ui.main.MainActivity;

import java.util.List;

public class SavedRoutesActivity extends AppCompatActivity {

    private SavedRouteAdapter adapter;
    private TextView tvEmpty;
    private RecyclerView rvSavedRoutes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_routes);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        tvEmpty = findViewById(R.id.tvEmptySavedRoutes);

        rvSavedRoutes = findViewById(R.id.rvSavedRoutes);
        rvSavedRoutes.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SavedRouteAdapter(new SavedRouteAdapter.OnSavedRouteListener() {
            @Override
            public void onOpen(SavedRoute route) {
                Intent intent = new Intent(SavedRoutesActivity.this, RouteDetailActivity.class);
                intent.putExtra(RouteDetailActivity.EXTRA_SAVED_ROUTE_ID, route.id);
                startActivity(intent);
            }

            @Override
            public void onDelete(SavedRoute route) {
                new AlertDialog.Builder(SavedRoutesActivity.this)
                        .setTitle("删除行程")
                        .setMessage("确定删除已保存行程「" + route.title + "」吗？")
                        .setPositiveButton("删除", (d, w) -> {
                            TravelDbHelper.getInstance(SavedRoutesActivity.this).deleteSavedRoute(route.id);
                            loadRoutes();
                            Toast.makeText(SavedRoutesActivity.this, "已删除", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }

            @Override
            public void onReimportToMap(SavedRoute route) {
                reimportStopsToMap(route);
            }
        });
        rvSavedRoutes.setAdapter(adapter);
    }

    private void reimportStopsToMap(SavedRoute route) {
        RoutePlan plan = route.getRoutePlan();
        if (plan == null || plan.stops == null || plan.stops.isEmpty()) {
            Toast.makeText(this, "该行程暂无有效站点坐标", Toast.LENGTH_SHORT).show();
            return;
        }
        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        int added = 0;
        int skipped = 0;
        for (RoutePlan.RouteStop stop : plan.stops) {
            if (stop.name == null || stop.name.trim().isEmpty()) continue;
            if (Math.abs(stop.latitude) < 0.1 || Math.abs(stop.longitude) < 0.1) continue;
            if (db.hasMarkerWithName(uid, stop.name)) {
                skipped++;
                continue;
            }
            String cat = (stop.category == null || stop.category.isEmpty()) ? PoiItem.CAT_ATTRACTION : stop.category;
            MapMarker m = new MapMarker(
                    uid, stop.name, cat, stop.latitude, stop.longitude,
                    "来自已存行程《" + route.title + "》",
                    MapMarker.SOURCE_POI, -1, true, 0
            );
            db.addMarker(m);
            added++;
        }
        String msg = added > 0
                ? ("已导回 " + added + " 个站点到地图标记" + (skipped > 0 ? "（跳过 " + skipped + " 个已有）" : ""))
                : "该行程站点均已在地图标记中";
        Snackbar.make(rvSavedRoutes, msg, Snackbar.LENGTH_LONG)
                .setAction("去地图", v -> {
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.putExtra(MainActivity.EXTRA_TARGET_TAB, MainActivity.TAB_MAP);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRoutes();
    }

    private void loadRoutes() {
        long uid = SessionManager.getCurrentUserId(this);
        List<SavedRoute> list = TravelDbHelper.getInstance(this).getSavedRoutesForUser(uid);
        adapter.setItems(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
