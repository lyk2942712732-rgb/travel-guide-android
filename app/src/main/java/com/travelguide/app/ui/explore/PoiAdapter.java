package com.travelguide.app.ui.explore;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.util.ImageStorageUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class PoiAdapter extends RecyclerView.Adapter<PoiAdapter.PoiVH> {

    public interface OnPoiListener {
        void onPoiClick(PoiItem poi);
        void onQuickAddMarker(PoiItem poi);
        void onToggleFavorite(PoiItem poi);
    }

    private final Context context;
    private final List<PoiItem> items = new ArrayList<>();
    private final Set<String> markedNames = new HashSet<>();
    private final Set<String> favoritedNames = new HashSet<>();
    private final OnPoiListener listener;

    public PoiAdapter(Context context, OnPoiListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<PoiItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void setMarkedNames(Set<String> names) {
        markedNames.clear();
        if (names != null) markedNames.addAll(names);
        notifyDataSetChanged();
    }

    public void setFavoritedNames(Set<String> names) {
        favoritedNames.clear();
        if (names != null) favoritedNames.addAll(names);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PoiVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_poi_grid, parent, false);
        return new PoiVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull PoiVH h, int position) {
        PoiItem poi = items.get(position);
        h.tvName.setText(poi.name);
        h.tvCategory.setText(poi.category);
        h.tvRating.setText(String.format(Locale.CHINA, "%.1f", poi.rating));
        h.tvPrice.setText(poi.price);
        h.tvBrief.setText(poi.brief);
        h.tvAddress.setText(poi.city != null && !poi.city.isEmpty() ? poi.city : poi.address);

        GradientDrawable badge = new GradientDrawable();
        badge.setCornerRadius(10f);
        if (PoiItem.CAT_FOOD.equals(poi.category)) {
            badge.setColor(Color.parseColor("#FDF1EC"));
            h.tvCategory.setTextColor(Color.parseColor("#C85A32"));
        } else if (PoiItem.CAT_HOTEL.equals(poi.category)) {
            badge.setColor(Color.parseColor("#EFF1F8"));
            h.tvCategory.setTextColor(Color.parseColor("#4A558C"));
        } else {
            badge.setColor(Color.parseColor("#EAF3F0"));
            h.tvCategory.setTextColor(Color.parseColor("#2B6E5B"));
        }
        h.tvCategory.setBackground(badge);

        // Live marked state pill!
        boolean isMarked = markedNames.contains(poi.name);
        if (isMarked) {
            h.btnQuickAdd.setText("已标记");
            h.btnQuickAdd.setBackgroundResource(R.drawable.bg_marked_pill);
        } else {
            h.btnQuickAdd.setText("+ 标记");
            h.btnQuickAdd.setBackgroundResource(R.drawable.bg_pill_dark_glass);
        }

        // Live favorite heart toggle
        boolean isFav = favoritedNames.contains(poi.name);
        h.btnFavorite.setImageResource(isFav ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        h.btnFavorite.setOnClickListener(v -> {
            v.animate().scaleX(1.22f).scaleY(1.22f).setDuration(90)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start())
                    .start();
            listener.onToggleFavorite(poi);
        });

        ImageStorageUtil.loadImage(context, h.ivCover, poi.imageResName, R.drawable.bg_photo_placeholder);

        h.itemView.setOnClickListener(v -> listener.onPoiClick(poi));
        h.btnQuickAdd.setOnClickListener(v -> {
            v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(100).start())
                    .start();
            listener.onQuickAddMarker(poi);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PoiVH extends RecyclerView.ViewHolder {
        ImageView ivCover;
        ImageButton btnFavorite;
        TextView tvCategory, tvRating, tvName, tvPrice, tvBrief, tvAddress, btnQuickAdd;

        PoiVH(@NonNull View v) {
            super(v);
            ivCover = v.findViewById(R.id.ivPoiCover);
            btnFavorite = v.findViewById(R.id.btnQuickFavorite);
            tvCategory = v.findViewById(R.id.tvPoiCategory);
            tvRating = v.findViewById(R.id.tvPoiRating);
            tvName = v.findViewById(R.id.tvPoiName);
            tvPrice = v.findViewById(R.id.tvPoiPrice);
            tvBrief = v.findViewById(R.id.tvPoiBrief);
            tvAddress = v.findViewById(R.id.tvPoiAddress);
            btnQuickAdd = v.findViewById(R.id.btnQuickAddMarker);
        }
    }
}
