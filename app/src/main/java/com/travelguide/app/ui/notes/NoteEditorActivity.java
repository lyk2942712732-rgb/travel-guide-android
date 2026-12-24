package com.travelguide.app.ui.notes;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.FavoritePlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.TravelNote;
import com.travelguide.app.model.User;
import com.travelguide.app.util.ImageStorageUtil;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class NoteEditorActivity extends AppCompatActivity {

    public static final String EXTRA_EDIT_NOTE_ID = "extra_edit_note_id";
    private static final int REQ_PICK_NOTE_IMAGE = 4001;

    private TextInputEditText etTitle, etLocations, etContent;
    private NoteImageAdapter imageAdapter;
    private TravelNote editingNote;
    private String initialTitle = "", initialLocations = "", initialContent = "";
    private int initialImageCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_editor);

        findViewById(R.id.btnBack).setOnClickListener(v -> handleExitWithDraftCheck());

        TextView tvEditorTitle = findViewById(R.id.tvEditorTitle);
        etTitle = findViewById(R.id.etNoteTitle);
        etLocations = findViewById(R.id.etNoteLocations);
        etContent = findViewById(R.id.etNoteContent);

        RecyclerView rvImages = findViewById(R.id.rvEditorImages);
        rvImages.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        imageAdapter = new NoteImageAdapter(this, true, pos -> imageAdapter.removeAt(pos));
        rvImages.setAdapter(imageAdapter);

        long editId = getIntent().getLongExtra(EXTRA_EDIT_NOTE_ID, -1);
        if (editId > 0) {
            editingNote = TravelDbHelper.getInstance(this).getNoteById(editId);
            if (editingNote != null) {
                tvEditorTitle.setText("编辑个人攻略");
                etTitle.setText(editingNote.title);
                etLocations.setText(editingNote.locationNames);
                etContent.setText(editingNote.content);
                imageAdapter.setPaths(editingNote.getImagePaths());
                initialTitle = editingNote.title == null ? "" : editingNote.title;
                initialLocations = editingNote.locationNames == null ? "" : editingNote.locationNames;
                initialContent = editingNote.content == null ? "" : editingNote.content;
                initialImageCount = editingNote.getImagePaths().size();
            }
        }

        findViewById(R.id.btnPickMarkersForNote).setOnClickListener(v -> showPickMarkersDialog());
        findViewById(R.id.btnPickImage).setOnClickListener(v -> pickLocalImages());
        findViewById(R.id.btnSaveNote).setOnClickListener(v -> saveNote());
    }

    @Override
    public void onBackPressed() {
        handleExitWithDraftCheck();
    }

    private boolean hasUnsavedChanges() {
        String t = etTitle.getText() == null ? "" : etTitle.getText().toString().trim();
        String l = etLocations.getText() == null ? "" : etLocations.getText().toString().trim();
        String c = etContent.getText() == null ? "" : etContent.getText().toString().trim();
        return !t.equals(initialTitle.trim())
                || !l.equals(initialLocations.trim())
                || !c.equals(initialContent.trim())
                || imageAdapter.getPaths().size() != initialImageCount;
    }

    private void handleExitWithDraftCheck() {
        if (!hasUnsavedChanges()) {
            finish();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("放弃未保存的内容？")
                .setMessage("当前攻略内容尚未发布，直接退出将丢失已编辑文字与配图。")
                .setPositiveButton("直接离开", (d, w) -> finish())
                .setNegativeButton("继续编辑", null)
                .show();
    }

    private void showPickMarkersDialog() {
        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        List<MapMarker> markers = db.getMarkersForUser(uid);
        List<FavoritePlace> favs = db.getFavoritesForUser(uid);

        List<String> rawNames = new ArrayList<>();
        List<String> displayLabels = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (MapMarker m : markers) {
            if (seen.add(m.name)) {
                rawNames.add(m.name);
                displayLabels.add(m.name + "（地图标记）");
            }
        }
        for (FavoritePlace f : favs) {
            if (seen.add(f.name)) {
                rawNames.add(f.name);
                displayLabels.add(f.name + "（我的收藏）");
            }
        }

        if (rawNames.isEmpty()) {
            Toast.makeText(this, "地图标记与我的收藏中暂无地点，可先去发现页或地图页添加", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = displayLabels.toArray(new String[0]);
        boolean[] checked = new boolean[rawNames.size()];
        String curText = etLocations.getText() == null ? "" : etLocations.getText().toString();
        for (int i = 0; i < rawNames.size(); i++) {
            checked[i] = curText.contains(rawNames.get(i));
        }

        new AlertDialog.Builder(this)
                .setTitle("从地图标记与我的收藏选择地点")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("填入", (d, w) -> {
                    Set<String> merged = new LinkedHashSet<>();
                    if (!TextUtils.isEmpty(curText.trim())) {
                        for (String part : curText.split("[,，、\\s]+")) {
                            if (!part.trim().isEmpty()) merged.add(part.trim());
                        }
                    }
                    for (int i = 0; i < rawNames.size(); i++) {
                        if (checked[i]) merged.add(rawNames.get(i));
                    }
                    etLocations.setText(TextUtils.join("，", merged));
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void pickLocalImages() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(intent, REQ_PICK_NOTE_IMAGE);
        } catch (Exception e) {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            fallback.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(Intent.createChooser(fallback, "选择攻略图片（支持多选）"), REQ_PICK_NOTE_IMAGE);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_NOTE_IMAGE && resultCode == Activity.RESULT_OK && data != null) {
            List<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri u = clip.getItemAt(i).getUri();
                    if (u != null) uris.add(u);
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            int added = 0;
            for (Uri uri : uris) {
                String savedPath = ImageStorageUtil.copyImageToInternal(this, uri, "note_images");
                if (savedPath != null) {
                    imageAdapter.addPath(savedPath);
                    added++;
                }
            }
            if (added > 0) {
                Toast.makeText(this, "已添加 " + added + " 张配图", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "图片读取失败，请重试", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void saveNote() {
        String title = etTitle.getText() == null ? "" : etTitle.getText().toString().trim();
        String locations = etLocations.getText() == null ? "" : etLocations.getText().toString().trim();
        String content = etContent.getText() == null ? "" : etContent.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            Toast.makeText(this, "请输入攻略标题", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(content)) {
            Toast.makeText(this, "请输入攻略正文内容", Toast.LENGTH_SHORT).show();
            return;
        }

        TravelDbHelper db = TravelDbHelper.getInstance(this);
        if (editingNote != null) {
            editingNote.title = title;
            editingNote.locationNames = locations;
            editingNote.content = content;
            editingNote.setImagePaths(imageAdapter.getPaths());
            db.updateNote(editingNote);
            Toast.makeText(this, "攻略已更新保存", Toast.LENGTH_SHORT).show();
        } else {
            User user = SessionManager.getCurrentUser(this);
            TravelNote note = new TravelNote();
            note.userId = user != null ? user.id : SessionManager.getCurrentUserId(this);
            note.authorName = user != null ? user.nickname : "旅行者";
            note.title = title;
            note.locationNames = locations;
            note.content = content;
            note.setImagePaths(imageAdapter.getPaths());
            db.insertNote(note);
            Toast.makeText(this, "攻略已发布并保存到本地数据库", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
