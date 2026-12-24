package com.travelguide.app.ui.notes;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.travelguide.app.R;
import com.travelguide.app.util.ImageStorageUtil;
import com.travelguide.app.util.UiFeedbackUtil;

import java.util.ArrayList;
import java.util.List;

public class NoteImageAdapter extends RecyclerView.Adapter<NoteImageAdapter.ImgVH> {

    public interface OnRemoveListener {
        void onRemove(int position);
    }

    private final Context context;
    private final List<String> paths = new ArrayList<>();
    private final boolean editable;
    private final OnRemoveListener removeListener;

    public NoteImageAdapter(Context context, boolean editable, OnRemoveListener removeListener) {
        this.context = context;
        this.editable = editable;
        this.removeListener = removeListener;
    }

    public void setPaths(List<String> list) {
        paths.clear();
        if (list != null) paths.addAll(list);
        notifyDataSetChanged();
    }

    public List<String> getPaths() {
        return new ArrayList<>(paths);
    }

    public void addPath(String path) {
        paths.add(path);
        notifyItemInserted(paths.size() - 1);
    }

    public void removeAt(int pos) {
        if (pos >= 0 && pos < paths.size()) {
            paths.remove(pos);
            notifyItemRemoved(pos);
            notifyItemRangeChanged(pos, paths.size() - pos);
        }
    }

    @NonNull
    @Override
    public ImgVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note_image, parent, false);
        if (!editable) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            float density = context.getResources().getDisplayMetrics().density;
            lp.width = (int) (210 * density);
            lp.height = (int) (144 * density);
            v.setLayoutParams(lp);
        }
        return new ImgVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ImgVH h, int position) {
        ImageStorageUtil.loadImage(context, h.ivThumb, paths.get(position), R.drawable.bg_photo_placeholder);
        if (editable) {
            h.btnRemove.setVisibility(View.VISIBLE);
            h.btnRemove.setOnClickListener(v -> {
                int pos = h.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && removeListener != null) {
                    removeListener.onRemove(pos);
                }
            });
        } else {
            h.btnRemove.setVisibility(View.GONE);
            h.ivThumb.setOnClickListener(v -> {
                int pos = h.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    UiFeedbackUtil.showFullscreenImageViewer(context, paths, pos);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return paths.size();
    }

    static class ImgVH extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView btnRemove;

        ImgVH(@NonNull View v) {
            super(v);
            ivThumb = v.findViewById(R.id.ivThumb);
            btnRemove = v.findViewById(R.id.btnRemoveImg);
        }
    }
}
