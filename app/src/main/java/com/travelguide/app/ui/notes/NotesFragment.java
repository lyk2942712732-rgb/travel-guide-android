package com.travelguide.app.ui.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.google.android.material.chip.ChipGroup;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.TravelNote;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NotesFragment extends Fragment {

    private RecyclerView rvNotes;
    private NoteAdapter adapter;
    private TextView tvEmpty;
    private ChipGroup chipGroup;
    private EditText etNoteSearch;
    private ImageButton btnClearSearch;
    private int filterMode = 0; // 0=all, 1=others, 2=mine
    private String searchKeyword = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_notes, container, false);

        tvEmpty = view.findViewById(R.id.tvEmptyNotes);
        rvNotes = view.findViewById(R.id.rvNotes);
        rvNotes.setLayoutManager(new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL));

        long uid = SessionManager.getCurrentUserId(requireContext());
        adapter = new NoteAdapter(requireContext(), uid, note -> {
            Intent intent = new Intent(requireContext(), NoteDetailActivity.class);
            intent.putExtra(NoteDetailActivity.EXTRA_NOTE_ID, note.id);
            startActivity(intent);
        });
        rvNotes.setAdapter(adapter);

        etNoteSearch = view.findViewById(R.id.etNoteSearch);
        btnClearSearch = view.findViewById(R.id.btnClearNoteSearch);
        etNoteSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchKeyword = s == null ? "" : s.toString().trim();
                btnClearSearch.setVisibility(searchKeyword.isEmpty() ? View.GONE : View.VISIBLE);
                refreshNotes();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        btnClearSearch.setOnClickListener(v -> etNoteSearch.setText(""));

        chipGroup = view.findViewById(R.id.chipGroupNoteFilter);
        chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipNotesOthers) filterMode = 1;
            else if (checkedId == R.id.chipNotesMine) filterMode = 2;
            else filterMode = 0;
            refreshNotes();
        });

        view.findViewById(R.id.fabNewNote).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), NoteEditorActivity.class)));

        refreshNotes();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshNotes();
    }

    public void scrollToTop() {
        if (rvNotes != null) {
            rvNotes.smoothScrollToPosition(0);
        }
    }

    public void selectMineFilter() {
        filterMode = 2;
        if (chipGroup != null) {
            chipGroup.check(R.id.chipNotesMine);
        }
        refreshNotes();
    }

    public void refreshNotes() {
        if (!isAdded() || getContext() == null) return;
        long uid = SessionManager.getCurrentUserId(requireContext());
        List<TravelNote> raw = TravelDbHelper.getInstance(requireContext()).getNotes(uid, filterMode);
        List<TravelNote> filtered;
        if (TextUtils.isEmpty(searchKeyword)) {
            filtered = raw;
        } else {
            String kw = searchKeyword.toLowerCase(Locale.ROOT);
            filtered = new ArrayList<>();
            for (TravelNote n : raw) {
                String hay = (n.title + " " + n.content + " " + n.locationNames + " " + n.authorName)
                        .toLowerCase(Locale.ROOT);
                if (hay.contains(kw)) filtered.add(n);
            }
        }
        adapter.setItems(filtered);
        tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (filtered.isEmpty() && !TextUtils.isEmpty(searchKeyword)) {
            tvEmpty.setText("未找到包含「" + searchKeyword + "」的攻略笔记");
        } else {
            tvEmpty.setText("暂无笔记，点击右上角「+ 写笔记」开始记录");
        }
    }
}
