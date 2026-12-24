package com.travelguide.app.ui.explore;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.util.ImageStorageUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Horizontal carousel adapter for live Hot Cities ranked by Gaode real-time scenic area activity heat.
 * Tapping a city card flies directly to that city's landmark region on the Map tab.
 */
public class HotCityAdapter extends RecyclerView.Adapter<HotCityAdapter.CityVH> {

    public interface OnCityClickListener {
        void onCityClick(AMapApiService.HotCityInfo city);
    }

    private final Context context;
    private final List<AMapApiService.HotCityInfo> items = new ArrayList<>();
    private final OnCityClickListener listener;

    public HotCityAdapter(Context context, OnCityClickListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<AMapApiService.HotCityInfo> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CityVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_poi_hero, parent, false);
        return new CityVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull CityVH h, int position) {
        AMapApiService.HotCityInfo hc = items.get(position);
        h.tvTitle.setText(hc.city);
        h.tvSub.setText("代表景观：" + hc.landmarkName);
        h.tvHeat.setText(hc.heatBadge);
        ImageStorageUtil.loadImage(context, h.ivPhoto, hc.coverUrl, R.drawable.bg_photo_placeholder);
        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onCityClick(hc);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class CityVH extends RecyclerView.ViewHolder {
        ImageView ivPhoto;
        TextView tvHeat, tvTitle, tvSub;

        CityVH(@NonNull View v) {
            super(v);
            ivPhoto = v.findViewById(R.id.ivHeroPhoto);
            tvHeat = v.findViewById(R.id.tvHeroHeat);
            tvTitle = v.findViewById(R.id.tvHeroTitle);
            tvSub = v.findViewById(R.id.tvHeroSub);
        }
    }
}
