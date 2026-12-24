package com.travelguide.app.ui.map;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.model.MapMarker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Editorial connected-thread adapter for the map bottom itinerary dock.
 * Tapping the numbered circle toggles route inclusion; clean overflow menu holds edit/delete actions.
 */
public class MarkerPanelAdapter extends RecyclerView.Adapter<MarkerPanelAdapter.MarkerVH> {

    public interface OnMarkerActionListener {
        void onMarkerClick(MapMarker marker);
        void onToggleSelect(MapMarker marker, boolean selected);
        void onEditMarker(MapMarker marker);
        void onDeleteMarker(MapMarker marker);
        void onStartDrag(RecyclerView.ViewHolder viewHolder);
        void onOrderChanged(List<MapMarker> orderedList);
    }

    private final List<MapMarker> items = new ArrayList<>();
    private final OnMarkerActionListener listener;

    public MarkerPanelAdapter(OnMarkerActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<MapMarker> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public List<MapMarker> getItems() {
        return new ArrayList<>(items);
    }

    public void onItemMove(int fromPos, int toPos) {
        if (fromPos < 0 || toPos < 0 || fromPos >= items.size() || toPos >= items.size()) return;
        Collections.swap(items, fromPos, toPos);
        notifyItemMoved(fromPos, toPos);
        notifyItemChanged(fromPos);
        notifyItemChanged(toPos);
    }

    public void onDragFinished() {
        notifyDataSetChanged();
        if (listener != null) {
            listener.onOrderChanged(new ArrayList<>(items));
        }
    }

    @NonNull
    @Override
    public MarkerVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_marker_panel, parent, false);
        return new MarkerVH(v);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull MarkerVH h, int position) {
        MapMarker m = items.get(position);
        h.tvOrder.setText(String.valueOf(position + 1));
        h.tvName.setText(m.name);

        h.viewLineTop.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        h.viewLineBottom.setVisibility(position == items.size() - 1 ? View.INVISIBLE : View.VISIBLE);

        // Selected vs Unselected tactile numbered circle styling
        if (m.isSelected) {
            h.tvOrder.setBackgroundResource(R.drawable.bg_circle_order);
            h.tvOrder.setTextColor(Color.WHITE);
            h.cardRow.setAlpha(1.0f);
        } else {
            h.tvOrder.setBackgroundResource(R.drawable.bg_circle_order_unselected);
            h.tvOrder.setTextColor(Color.parseColor("#8C929F"));
            h.cardRow.setAlpha(0.68f);
        }

        String remarkPart = (m.remark == null || m.remark.trim().isEmpty()) ? "暂无备注" : m.remark.trim();
        h.tvMeta.setText(m.category + " · " + remarkPart);

        // Restrained warm editorial source tag
        h.tvSource.setText(m.source);
        GradientDrawable srcBg = new GradientDrawable();
        srcBg.setCornerRadius(10f);
        if (MapMarker.SOURCE_MANUAL.equals(m.source)) {
            srcBg.setColor(Color.parseColor("#FBF4E8"));
            h.tvSource.setTextColor(Color.parseColor("#A66D1F"));
        } else if (MapMarker.SOURCE_POI.equals(m.source)) {
            srcBg.setColor(Color.parseColor("#EAF3F0"));
            h.tvSource.setTextColor(Color.parseColor("#2B6E5B"));
        } else {
            srcBg.setColor(Color.parseColor("#F1EFEA"));
            h.tvSource.setTextColor(Color.parseColor("#5A606B"));
        }
        h.tvSource.setBackground(srcBg);

        // Tap numbered circle to toggle inclusion in route
        h.tvOrder.setOnClickListener(v -> {
            m.isSelected = !m.isSelected;
            notifyItemChanged(h.getAdapterPosition());
            if (listener != null) listener.onToggleSelect(m, m.isSelected);
        });

        // Tap card to fly map to marker
        h.cardRow.setOnClickListener(v -> {
            if (listener != null) listener.onMarkerClick(m);
        });

        // Clean overflow menu for edit / delete / select toggle
        h.btnMore.setOnClickListener(v -> {
            String toggleLabel = m.isSelected ? "暂不纳入本次路线" : "纳入本次路线";
            String[] actions = {"在地图定位查看", toggleLabel, "编辑名称与备注", "删除该标记点"};
            new AlertDialog.Builder(v.getContext())
                    .setTitle(m.name)
                    .setItems(actions, (d, which) -> {
                        if (listener == null) return;
                        if (which == 0) {
                            listener.onMarkerClick(m);
                        } else if (which == 1) {
                            m.isSelected = !m.isSelected;
                            notifyItemChanged(h.getAdapterPosition());
                            listener.onToggleSelect(m, m.isSelected);
                        } else if (which == 2) {
                            listener.onEditMarker(m);
                        } else if (which == 3) {
                            listener.onDeleteMarker(m);
                        }
                    })
                    .show();
        });

        h.ivDragHandle.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && listener != null) {
                listener.onStartDrag(h);
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class MarkerVH extends RecyclerView.ViewHolder {
        View viewLineTop, viewLineBottom, cardRow;
        TextView tvOrder, tvName, tvSource, tvMeta;
        ImageButton btnMore;
        ImageView ivDragHandle;

        MarkerVH(@NonNull View v) {
            super(v);
            viewLineTop = v.findViewById(R.id.viewMarkerLineTop);
            viewLineBottom = v.findViewById(R.id.viewMarkerLineBottom);
            cardRow = v.findViewById(R.id.cardMarkerRow);
            tvOrder = v.findViewById(R.id.tvMarkerOrder);
            tvName = v.findViewById(R.id.tvMarkerName);
            tvSource = v.findViewById(R.id.tvMarkerSource);
            tvMeta = v.findViewById(R.id.tvMarkerMeta);
            btnMore = v.findViewById(R.id.btnMarkerMore);
            ivDragHandle = v.findViewById(R.id.ivDragHandle);
        }
    }
}
