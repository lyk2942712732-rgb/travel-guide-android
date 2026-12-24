package com.travelguide.app.ui.map;

import android.content.Context;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.util.ImageStorageUtil;

import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.infowindow.InfoWindow;

/**
 * Custom OSMDroid InfoWindow for categorized POI markers showing image, title, category, price, brief, address, favorite, and marker actions.
 */
public class PoiMapInfoWindow extends InfoWindow {

    public interface OnPoiInfoAction {
        void onOpenDetail(PoiItem poi);
        void onAddToMarkers(PoiItem poi);
        void onToggleFavorite(PoiItem poi);
    }

    private final Context context;
    private final PoiItem poi;
    private final OnPoiInfoAction action;

    public PoiMapInfoWindow(Context context, MapView mapView, PoiItem poi, OnPoiInfoAction action) {
        super(R.layout.view_poi_map_info, mapView);
        this.context = context;
        this.poi = poi;
        this.action = action;
    }

    @Override
    public void onOpen(Object item) {
        closeAllInfoWindowsOn(mMapView);

        ImageView ivCover = mView.findViewById(R.id.ivInfoCover);
        TextView tvTitle = mView.findViewById(R.id.tvInfoTitle);
        TextView tvCategory = mView.findViewById(R.id.tvInfoCategory);
        TextView tvPrice = mView.findViewById(R.id.tvInfoPrice);
        TextView tvBrief = mView.findViewById(R.id.tvInfoBrief);
        TextView tvAddress = mView.findViewById(R.id.tvInfoAddress);
        ImageButton btnFavorite = mView.findViewById(R.id.btnInfoFavorite);
        MaterialButton btnAddMarker = mView.findViewById(R.id.btnInfoAddMarker);

        ImageStorageUtil.loadImage(context, ivCover, poi.imageResName, R.drawable.bg_photo_placeholder);
        tvTitle.setText(poi.name);
        tvCategory.setText(poi.category);
        tvPrice.setText(poi.price);
        tvBrief.setText(poi.brief);
        tvAddress.setText(poi.address);

        long uid = SessionManager.getCurrentUserId(context);
        TravelDbHelper db = TravelDbHelper.getInstance(context);
        boolean isMarked = db.hasMarkerWithName(uid, poi.name);
        boolean isFav = db.isFavorited(uid, poi.name);

        btnAddMarker.setText(isMarked ? "已标记" : "+ 标记");
        btnFavorite.setImageResource(isFav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);

        btnFavorite.setOnClickListener(v -> {
            if (action != null) action.onToggleFavorite(poi);
            boolean nowFav = TravelDbHelper.getInstance(context).isFavorited(uid, poi.name);
            btnFavorite.setImageResource(nowFav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        });

        mView.findViewById(R.id.btnInfoDetail).setOnClickListener(v -> {
            close();
            if (action != null) action.onOpenDetail(poi);
        });

        btnAddMarker.setOnClickListener(v -> {
            close();
            if (action != null) action.onAddToMarkers(poi);
        });
    }

    @Override
    public void onClose() {
    }
}
