package com.travelguide.app.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.FavoritePlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.ui.poi.PoiDetailActivity;
import com.travelguide.app.util.ImageStorageUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Displays user's independent bookmarked places.
 * Each favorite supports 1-tap flying directly to its coordinate on the Map AND 1-tap adding into active Map Markers.
 */
public class FavoritesActivity extends AppCompatActivity {

    private FavAdapter adapter;
    private TextView tvCount, tvEmpty;
    private RecyclerView rvFavorites;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorites);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        tvCount = findViewById(R.id.tvFavoritesCount);
        tvEmpty = findViewById(R.id.tvEmptyFavorites);
        rvFavorites = findViewById(R.id.rvFavorites);
        rvFavorites.setLayoutManager(new LinearLayoutManager(this));

        adapter = new FavAdapter();
        rvFavorites.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadFavorites();
    }

    private void reloadFavorites() {
        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        List<FavoritePlace> favs = db.getFavoritesForUser(uid);
        List<MapMarker> markers = db.getMarkersForUser(uid);
        Set<String> markerNames = new HashSet<>();
        for (MapMarker m : markers) markerNames.add(m.name);

        adapter.setData(favs, markerNames);
        tvCount.setText(favs.size() + " 个地点");
        tvEmpty.setVisibility(favs.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void jumpToMapLocation(FavoritePlace fp) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_TARGET_TAB, MainActivity.TAB_MAP);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LAT, fp.latitude);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LNG, fp.longitude);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LABEL, fp.name);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private class FavAdapter extends RecyclerView.Adapter<FavAdapter.VH> {
        private final List<FavoritePlace> items = new ArrayList<>();
        private final Set<String> markedNames = new HashSet<>();

        void setData(List<FavoritePlace> list, Set<String> marked) {
            items.clear();
            if (list != null) items.addAll(list);
            markedNames.clear();
            if (marked != null) markedNames.addAll(marked);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_favorite_place, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            FavoritePlace fp = items.get(position);
            h.tvName.setText(fp.name);
            h.tvCategory.setText(fp.category);
            h.tvAddress.setText(fp.address == null || fp.address.isEmpty() ? fp.city : fp.address);
            h.tvPrice.setText(fp.price == null || fp.price.isEmpty() ? "收藏地点" : fp.price);
            ImageStorageUtil.loadImage(FavoritesActivity.this, h.ivCover, fp.imageResName, R.drawable.bg_photo_placeholder);

            boolean isMarked = markedNames.contains(fp.name);
            if (isMarked) {
                h.btnAddMarker.setText("已在地图标记");
                h.btnAddMarker.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        getResources().getColor(R.color.cat_attraction)));
            } else {
                h.btnAddMarker.setText("+ 加入地图标记");
                h.btnAddMarker.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        getResources().getColor(R.color.accent)));
            }

            h.itemView.setOnClickListener(v -> {
                if (fp.poiId > 0) {
                    Intent i = new Intent(FavoritesActivity.this, PoiDetailActivity.class);
                    i.putExtra(PoiDetailActivity.EXTRA_POI_ID, fp.poiId);
                    startActivity(i);
                } else {
                    jumpToMapLocation(fp);
                }
            });

            h.btnLocateMap.setOnClickListener(v -> jumpToMapLocation(fp));

            h.btnAddMarker.setOnClickListener(v -> {
                long uid = SessionManager.getCurrentUserId(FavoritesActivity.this);
                TravelDbHelper db = TravelDbHelper.getInstance(FavoritesActivity.this);
                if (db.hasMarkerWithName(uid, fp.name)) {
                    Toast.makeText(FavoritesActivity.this, "「" + fp.name + "」已在当前地图标记中", Toast.LENGTH_SHORT).show();
                    return;
                }
                MapMarker marker = new MapMarker(
                        uid, fp.name, fp.category, fp.latitude, fp.longitude,
                        "来自收藏 · " + (fp.price == null ? "" : fp.price),
                        MapMarker.SOURCE_POI, fp.poiId, true, 0
                );
                db.addMarker(marker);
                reloadFavorites();
                Snackbar.make(rvFavorites, "已将「" + fp.name + "」加入当前地图标记", Snackbar.LENGTH_LONG)
                        .setAction("去地图", a -> jumpToMapLocation(fp))
                        .show();
            });

            h.btnRemove.setOnClickListener(v -> {
                TravelDbHelper db = TravelDbHelper.getInstance(FavoritesActivity.this);
                db.removeFavoriteById(fp.id);
                reloadFavorites();
                Snackbar.make(rvFavorites, "已取消收藏「" + fp.name + "」", Snackbar.LENGTH_LONG)
                        .setAction("撤销", a -> {
                            db.addFavorite(fp);
                            reloadFavorites();
                        })
                        .show();
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            ImageView ivCover;
            TextView tvName, tvCategory, tvAddress, tvPrice, btnRemove;
            MaterialButton btnLocateMap, btnAddMarker;

            VH(@NonNull View v) {
                super(v);
                ivCover = v.findViewById(R.id.ivFavCover);
                tvName = v.findViewById(R.id.tvFavName);
                tvCategory = v.findViewById(R.id.tvFavCategory);
                tvAddress = v.findViewById(R.id.tvFavAddress);
                tvPrice = v.findViewById(R.id.tvFavPrice);
                btnRemove = v.findViewById(R.id.btnFavRemove);
                btnLocateMap = v.findViewById(R.id.btnFavLocateMap);
                btnAddMarker = v.findViewById(R.id.btnFavAddMarker);
            }
        }
    }
}
