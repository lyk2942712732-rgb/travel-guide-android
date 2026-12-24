package com.travelguide.app.ui.route;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.model.MapMarker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Allows users to inspect and adjust the order of selected markers directly inside RoutePlannerActivity.
 */
public class RouteOrderAdapter extends RecyclerView.Adapter<RouteOrderAdapter.OrderVH> {

    public interface OnOrderModifiedListener {
        void onOrderModified(List<MapMarker> newOrder);
    }

    private final List<MapMarker> items = new ArrayList<>();
    private final OnOrderModifiedListener listener;

    public RouteOrderAdapter(OnOrderModifiedListener listener) {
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

    public void moveItem(int from, int to) {
        if (from < 0 || to < 0 || from >= items.size() || to >= items.size() || from == to) return;
        Collections.swap(items, from, to);
        notifyDataSetChanged();
        if (listener != null) listener.onOrderModified(new ArrayList<>(items));
    }

    @NonNull
    @Override
    public OrderVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_route_order, parent, false);
        return new OrderVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderVH h, int position) {
        MapMarker m = items.get(position);
        h.tvNum.setText(String.valueOf(position + 1));
        h.tvName.setText(m.name + "（" + m.category + "）");

        h.btnUp.setAlpha(position == 0 ? 0.3f : 1.0f);
        h.btnDown.setAlpha(position == items.size() - 1 ? 0.3f : 1.0f);

        h.btnUp.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos > 0) moveItem(pos, pos - 1);
        });
        h.btnDown.setOnClickListener(v -> {
            int pos = h.getAdapterPosition();
            if (pos >= 0 && pos < items.size() - 1) moveItem(pos, pos + 1);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class OrderVH extends RecyclerView.ViewHolder {
        TextView tvNum, tvName, btnUp, btnDown;

        OrderVH(@NonNull View v) {
            super(v);
            tvNum = v.findViewById(R.id.tvStopOrderNum);
            tvName = v.findViewById(R.id.tvStopOrderName);
            btnUp = v.findViewById(R.id.btnMoveUp);
            btnDown = v.findViewById(R.id.btnMoveDown);
        }
    }
}
