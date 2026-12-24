package com.travelguide.app.ui.route;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.model.RoutePlan;
import com.travelguide.app.model.SavedRoute;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class SavedRouteAdapter extends RecyclerView.Adapter<SavedRouteAdapter.SavedVH> {

    public interface OnSavedRouteListener {
        void onOpen(SavedRoute route);
        void onDelete(SavedRoute route);
        void onReimportToMap(SavedRoute route);
    }

    private final List<SavedRoute> items = new ArrayList<>();
    private final OnSavedRouteListener listener;
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);

    public SavedRouteAdapter(OnSavedRouteListener listener) {
        this.listener = listener;
    }

    public void setItems(List<SavedRoute> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SavedVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_saved_route, parent, false);
        return new SavedVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull SavedVH h, int position) {
        SavedRoute r = items.get(position);
        h.tvTitle.setText(r.title);
        h.tvEngine.setText(r.engineType);
        h.tvStops.setText("路线：" + r.stopsSummary);
        h.tvMeta.setText(r.preferencesSummary + " · 保存于 " + sdf.format(new Date(r.createdAt)));

        RoutePlan plan = r.getRoutePlan();
        int totalStops = plan != null && plan.stops != null ? plan.stops.size() : 0;
        SharedPreferences sp = h.itemView.getContext().getSharedPreferences("trip_checkins", Context.MODE_PRIVATE);
        Set<String> checked = sp.getStringSet("route_" + r.id, null);
        int done = checked == null ? 0 : checked.size();
        if (totalStops > 0 && done >= totalStops) {
            h.tvCheckIn.setText(String.format(Locale.CHINA, "已完成打卡 %d/%d 站", done, totalStops));
            h.tvCheckIn.setTextColor(h.itemView.getContext().getResources().getColor(R.color.cat_attraction));
        } else if (done > 0) {
            h.tvCheckIn.setText(String.format(Locale.CHINA, "随行打卡 %d/%d 站", done, totalStops));
            h.tvCheckIn.setTextColor(h.itemView.getContext().getResources().getColor(R.color.accent));
        } else {
            h.tvCheckIn.setText(String.format(Locale.CHINA, "共 %d 站 · 尚未打卡", totalStops));
            h.tvCheckIn.setTextColor(h.itemView.getContext().getResources().getColor(R.color.text_hint));
        }

        h.itemView.setOnClickListener(v -> listener.onOpen(r));
        h.btnDelete.setOnClickListener(v -> listener.onDelete(r));
        h.btnReimport.setOnClickListener(v -> listener.onReimportToMap(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class SavedVH extends RecyclerView.ViewHolder {
        TextView tvTitle, tvEngine, tvStops, tvMeta, tvCheckIn, btnReimport;
        ImageButton btnDelete;

        SavedVH(@NonNull View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvSavedTitle);
            tvEngine = v.findViewById(R.id.tvSavedEngine);
            tvStops = v.findViewById(R.id.tvSavedStops);
            tvMeta = v.findViewById(R.id.tvSavedMeta);
            tvCheckIn = v.findViewById(R.id.tvSavedCheckIn);
            btnReimport = v.findViewById(R.id.btnReimportToMap);
            btnDelete = v.findViewById(R.id.btnDeleteSavedRoute);
        }
    }
}
