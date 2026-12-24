package com.travelguide.app.ui.route;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.util.MapPinFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RouteTimelineAdapter extends RecyclerView.Adapter<RouteTimelineAdapter.StopVH> {

    private final List<RoutePlan.RouteStop> stops = new ArrayList<>();

    public void setStops(List<RoutePlan.RouteStop> list) {
        stops.clear();
        if (list != null) stops.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StopVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_route_timeline, parent, false);
        return new StopVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull StopVH h, int position) {
        RoutePlan.RouteStop s = stops.get(position);
        h.tvOrder.setText(String.valueOf(s.order));
        h.tvName.setText(s.name);
        h.tvSlot.setText(String.format(Locale.CHINA, "Day %d · %s · 停留 %s",
                Math.max(1, s.day), s.timeSlot, s.stayDuration));
        h.tvTransit.setText(s.transitFromPrev == null ? "" : s.transitFromPrev);
        h.tvAdvice.setText(s.advice);
        h.tvCategory.setText(s.category);

        h.viewLineTop.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        h.viewLineBottom.setVisibility(position == stops.size() - 1 ? View.INVISIBLE : View.VISIBLE);

        GradientDrawable badge = new GradientDrawable();
        badge.setCornerRadius(14f);
        badge.setColor(MapPinFactory.getCategoryColor(s.category));
        h.tvCategory.setBackground(badge);
    }

    @Override
    public int getItemCount() {
        return stops.size();
    }

    static class StopVH extends RecyclerView.ViewHolder {
        View viewLineTop, viewLineBottom;
        TextView tvTransit, tvOrder, tvName, tvSlot, tvCategory, tvAdvice;

        StopVH(@NonNull View v) {
            super(v);
            viewLineTop = v.findViewById(R.id.viewLineTop);
            viewLineBottom = v.findViewById(R.id.viewLineBottom);
            tvTransit = v.findViewById(R.id.tvTimelineTransit);
            tvOrder = v.findViewById(R.id.tvTimelineOrder);
            tvName = v.findViewById(R.id.tvTimelineName);
            tvSlot = v.findViewById(R.id.tvTimelineSlot);
            tvCategory = v.findViewById(R.id.tvTimelineCategory);
            tvAdvice = v.findViewById(R.id.tvTimelineAdvice);
        }
    }
}
