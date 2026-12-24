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
import com.travelguide.app.model.TravelNote;
import com.travelguide.app.util.ImageStorageUtil;

import java.util.ArrayList;
import java.util.List;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.NoteVH> {

    public interface OnNoteClickListener {
        void onNoteClick(TravelNote note);
    }

    private final Context context;
    private final long currentUserId;
    private final List<TravelNote> items = new ArrayList<>();
    private final OnNoteClickListener listener;

    public NoteAdapter(Context context, long currentUserId, OnNoteClickListener listener) {
        this.context = context;
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    public void setItems(List<TravelNote> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NoteVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note_card, parent, false);
        return new NoteVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteVH h, int position) {
        TravelNote note = items.get(position);
        boolean isMine = (note.userId == currentUserId);

        // Staggered editorial cover heights for natural waterfall rhythm
        float d = context.getResources().getDisplayMetrics().density;
        int coverHeightDp = (position % 3 == 0) ? 204 : ((position % 2 == 0) ? 168 : 186);
        ViewGroup.LayoutParams lp = h.frameCover.getLayoutParams();
        lp.height = (int) (coverHeightDp * d);
        h.frameCover.setLayoutParams(lp);

        h.tvTitle.setText(note.title);
        h.tvExcerpt.setText(note.content);
        h.tvAuthor.setText(note.authorName);
        h.tvOwnerBadge.setText(isMine ? "我的" : "游记");

        if (note.locationNames != null && !note.locationNames.trim().isEmpty()) {
            int cnt = note.locationNames.split("[,，、;；\\n]+").length;
            h.tvPlaceTag.setText("含" + cnt + "地 ›");
        } else {
            h.tvPlaceTag.setText("提取地名 ›");
        }

        List<String> imgs = note.getImagePaths();
        if (imgs.isEmpty()) {
            h.ivCover.setImageResource(R.drawable.bg_photo_placeholder);
            h.tvImgCount.setVisibility(View.GONE);
        } else {
            ImageStorageUtil.loadImage(context, h.ivCover, imgs.get(0), R.drawable.bg_photo_placeholder);
            h.tvImgCount.setVisibility(View.VISIBLE);
            h.tvImgCount.setText(imgs.size() + "图");
        }

        h.itemView.setOnClickListener(v -> listener.onNoteClick(note));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class NoteVH extends RecyclerView.ViewHolder {
        View frameCover;
        ImageView ivCover;
        TextView tvOwnerBadge, tvImgCount, tvTitle, tvExcerpt, tvAuthor, tvPlaceTag;

        NoteVH(@NonNull View v) {
            super(v);
            frameCover = v.findViewById(R.id.frameNoteCover);
            ivCover = v.findViewById(R.id.ivNoteCover);
            tvOwnerBadge = v.findViewById(R.id.tvNoteOwnerBadge);
            tvImgCount = v.findViewById(R.id.tvNoteImageCount);
            tvTitle = v.findViewById(R.id.tvNoteTitle);
            tvExcerpt = v.findViewById(R.id.tvNoteExcerpt);
            tvAuthor = v.findViewById(R.id.tvNoteAuthor);
            tvPlaceTag = v.findViewById(R.id.tvNotePlaceTag);
        }
    }
}
