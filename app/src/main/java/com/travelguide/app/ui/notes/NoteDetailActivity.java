package com.travelguide.app.ui.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.ExtractedPlace;
import com.travelguide.app.model.MapMarker;
import com.travelguide.app.model.PoiItem;
import com.travelguide.app.model.TravelNote;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.util.PlaceExtractor;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class NoteDetailActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID = "extra_note_id";

    private long noteId;
    private TravelNote note;
    private TextView tvTitle, tvMeta, tvContent, btnEdit, btnDelete;
    private RecyclerView rvImages;
    private ChipGroup containerPlaces;
    private MaterialButton btnImport;
    private final List<ExtractedPlace> extractedPlaces = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_detail);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        tvTitle = findViewById(R.id.tvDetailNoteTitle);
        tvMeta = findViewById(R.id.tvDetailNoteMeta);
        tvContent = findViewById(R.id.tvDetailNoteContent);
        btnEdit = findViewById(R.id.btnEditNote);
        btnDelete = findViewById(R.id.btnDeleteNote);
        rvImages = findViewById(R.id.rvDetailNoteImages);
        containerPlaces = findViewById(R.id.containerExtractedPlaces);
        btnImport = findViewById(R.id.btnImportPlacesToMap);

        rvImages.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));

        noteId = getIntent().getLongExtra(EXTRA_NOTE_ID, -1);

        btnEdit.setOnClickListener(v -> {
            Intent intent = new Intent(this, NoteEditorActivity.class);
            intent.putExtra(NoteEditorActivity.EXTRA_EDIT_NOTE_ID, noteId);
            startActivity(intent);
        });

        btnDelete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("删除攻略")
                .setMessage("确定要删除这篇个人攻略笔记吗？")
                .setPositiveButton("删除", (d, w) -> {
                    TravelDbHelper.getInstance(this).deleteNote(noteId);
                    Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("取消", null)
                .show());

        findViewById(R.id.btnSelectAllPlaces).setOnClickListener(v -> {
            long uid = SessionManager.getCurrentUserId(this);
            TravelDbHelper db = TravelDbHelper.getInstance(this);
            boolean anyUnselected = false;
            for (ExtractedPlace ep : extractedPlaces) {
                if (!db.hasMarkerWithName(uid, ep.name) && !ep.selected) {
                    anyUnselected = true;
                    break;
                }
            }
            for (ExtractedPlace ep : extractedPlaces) {
                if (!db.hasMarkerWithName(uid, ep.name)) {
                    ep.selected = anyUnselected;
                } else {
                    ep.selected = false;
                }
            }
            renderExtractedPlaces();
        });
        findViewById(R.id.btnAddCustomPlace).setOnClickListener(v -> showAddCustomPlaceDialog());
        btnImport.setOnClickListener(v -> importSelectedPlacesToMap());
        findViewById(R.id.btnOpenMapAfterImport).setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra(MainActivity.EXTRA_TARGET_TAB, MainActivity.TAB_MAP);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNoteDetail();
    }

    private void loadNoteDetail() {
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        note = db.getNoteById(noteId);
        if (note == null) {
            Toast.makeText(this, "攻略不存在", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvTitle.setText(note.title);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        long currentUid = SessionManager.getCurrentUserId(this);
        boolean isMine = (note.userId == currentUid);
        tvMeta.setText((isMine ? "我的攻略" : "他人攻略") + " · 作者：" + note.authorName
                + " · " + sdf.format(new Date(note.updatedAt)));
        tvContent.setText(note.content);

        btnEdit.setVisibility(isMine ? View.VISIBLE : View.GONE);
        btnDelete.setVisibility(isMine ? View.VISIBLE : View.GONE);

        List<String> imgs = note.getImagePaths();
        if (!imgs.isEmpty()) {
            rvImages.setVisibility(View.VISIBLE);
            NoteImageAdapter imgAdapter = new NoteImageAdapter(this, false, null);
            imgAdapter.setPaths(imgs);
            rvImages.setAdapter(imgAdapter);
        } else {
            rvImages.setVisibility(View.GONE);
        }

        List<PoiItem> pois = db.getPois("全部", "");
        extractedPlaces.clear();
        extractedPlaces.addAll(PlaceExtractor.extractPlaces(note.title, note.content, note.locationNames, pois));
        renderExtractedPlaces();
    }

    private void renderExtractedPlaces() {
        containerPlaces.removeAllViews();
        if (extractedPlaces.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("未自动识别到地名，可点击「+ 手动补充」添加。");
            tv.setTextColor(getResources().getColor(R.color.text_hint));
            tv.setTextSize(13f);
            containerPlaces.addView(tv);
            btnImport.setText("添加到地图标记");
            return;
        }

        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        for (ExtractedPlace ep : extractedPlaces) {
            boolean exists = db.hasMarkerWithName(uid, ep.name);
            Chip chip = new Chip(this);
            chip.setCheckable(true);
            boolean checked = ep.selected && !exists;
            ep.selected = checked;
            chip.setChecked(checked);
            chip.setText(exists ? (ep.name + " · 已标记") : ep.name);
            chip.setTextSize(13f);
            chip.setCloseIconResource(R.drawable.ic_pin_small);
            chip.setCloseIconTint(null);
            chip.setCloseIconVisible(true);
            chip.setCloseIconContentDescription("在地图查看 " + ep.name);
            stylePlaceChip(chip, checked, exists);
            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                ep.selected = isChecked;
                stylePlaceChip(chip, isChecked, exists);
                updateImportButtonCount();
            });
            chip.setOnCloseIconClickListener(v -> jumpPlaceDirectlyToMap(ep));
            containerPlaces.addView(chip);
        }
        updateImportButtonCount();
    }

    private void jumpPlaceDirectlyToMap(ExtractedPlace ep) {
        if (ep == null) return;
        if (ep.hasExactCoord && Math.abs(ep.latitude) > 0.1 && Math.abs(ep.longitude) > 0.1) {
            launchMapAt(ep.latitude, ep.longitude, ep.name);
            return;
        }
        Toast.makeText(this, "正在定位「" + ep.name + "」...", Toast.LENGTH_SHORT).show();
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        String amapKey = db.getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        String cityHint = PlaceExtractor.detectCityHint(
                note != null ? note.title : "", note != null ? note.content : "");

        Executors.newSingleThreadExecutor().execute(() -> {
            AMapApiService.GeoResult geo = AMapApiService.searchPlaceCoordinate(amapKey, ep.name, cityHint);
            if (!geo.success && !cityHint.isEmpty()) {
                geo = AMapApiService.searchPlaceCoordinate(amapKey, ep.name, "");
            }
            final AMapApiService.GeoResult res = geo;
            runOnUiThread(() -> {
                if (res.success) {
                    ep.latitude = res.latitude;
                    ep.longitude = res.longitude;
                    ep.hasExactCoord = true;
                    launchMapAt(res.latitude, res.longitude, ep.name);
                } else {
                    Toast.makeText(this, "暂未定位到「" + ep.name + "」，请尝试在地图页搜索", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void launchMapAt(double lat, double lng, String label) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_TARGET_TAB, MainActivity.TAB_MAP);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LAT, lat);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LNG, lng);
        intent.putExtra(MainActivity.EXTRA_FOCUS_LABEL, label);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    private void stylePlaceChip(Chip chip, boolean checked, boolean exists) {
        if (checked) {
            chip.setChipBackgroundColorResource(R.color.primary);
            chip.setTextColor(getResources().getColor(R.color.white));
            chip.setChipStrokeWidth(0f);
        } else if (exists) {
            chip.setChipBackgroundColorResource(R.color.cat_attraction_bg);
            chip.setTextColor(getResources().getColor(R.color.cat_attraction));
            chip.setChipStrokeWidth(0f);
        } else {
            chip.setChipBackgroundColorResource(R.color.bg_input);
            chip.setTextColor(getResources().getColor(R.color.text_primary));
            chip.setChipStrokeColorResource(R.color.divider);
            chip.setChipStrokeWidth(1.5f);
        }
    }

    private void updateImportButtonCount() {
        int count = 0;
        for (ExtractedPlace ep : extractedPlaces) {
            if (ep.selected) count++;
        }
        btnImport.setText(count > 0 ? ("导入 " + count + " 个地点到地图") : "添加到地图标记");
    }

    private void showAddCustomPlaceDialog() {
        EditText et = new EditText(this);
        et.setHint("输入全国任意地名（如：景山公园、布达拉宫）");
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(et, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("手动补充要提取的地名")
                .setView(box)
                .setPositiveButton("添加", (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (TextUtils.isEmpty(name)) return;
                    String cat = PlaceExtractor.guessCategory(name);
                    extractedPlaces.add(new ExtractedPlace(name, cat, 0, 0, -1, false));
                    renderExtractedPlaces();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void importSelectedPlacesToMap() {
        List<ExtractedPlace> toImport = new ArrayList<>();
        for (ExtractedPlace ep : extractedPlaces) {
            if (ep.selected) toImport.add(ep);
        }
        if (toImport.isEmpty()) {
            Toast.makeText(this, "请至少勾选 1 个地点", Toast.LENGTH_SHORT).show();
            return;
        }

        btnImport.setEnabled(false);
        btnImport.setText("正在定位并导入...");

        long uid = SessionManager.getCurrentUserId(this);
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        String amapKey = db.getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY);
        String noteTitle = note != null ? note.title : "旅游攻略";

        final String cityHint = PlaceExtractor.detectCityHint(
                note != null ? note.title : "", note != null ? note.content : "");

        Executors.newSingleThreadExecutor().execute(() -> {
            int addedCount = 0;
            int skippedCount = 0;
            List<String> failedNames = new ArrayList<>();
            for (ExtractedPlace ep : toImport) {
                if (db.hasMarkerWithName(uid, ep.name)) {
                    skippedCount++;
                    continue;
                }
                double lat = ep.latitude;
                double lng = ep.longitude;
                boolean coordOk = ep.hasExactCoord && Math.abs(lat) > 0.1 && Math.abs(lng) > 0.1;
                if (!coordOk) {
                    AMapApiService.GeoResult geo = AMapApiService.searchPlaceCoordinate(amapKey, ep.name, cityHint);
                    if (!geo.success && !cityHint.isEmpty()) {
                        geo = AMapApiService.searchPlaceCoordinate(amapKey, ep.name, "");
                    }
                    if (!geo.success) {
                        geo = AMapApiService.geocodeCity(amapKey, ep.name);
                    }
                    if (geo.success) {
                        lat = geo.latitude;
                        lng = geo.longitude;
                        ep.latitude = lat;
                        ep.longitude = lng;
                        ep.hasExactCoord = true;
                        coordOk = true;
                    }
                    try {
                        Thread.sleep(180);
                    } catch (InterruptedException ignored) {
                    }
                }
                if (!coordOk) {
                    failedNames.add(ep.name);
                    continue;
                }
                String remark = "提取自攻略《" + (noteTitle.length() > 16 ? noteTitle.substring(0, 16) + "…" : noteTitle) + "》";
                MapMarker marker = new MapMarker(
                        uid, ep.name, ep.category, lat, lng, remark,
                        MapMarker.SOURCE_NOTE, ep.matchedPoiId, true, 0
                );
                db.addMarker(marker);
                addedCount++;
            }

            final int finalAdded = addedCount;
            final int finalSkipped = skippedCount;
            final List<String> finalFailed = failedNames;
            runOnUiThread(() -> {
                btnImport.setEnabled(true);
                renderExtractedPlaces();
                StringBuilder sb = new StringBuilder();
                if (finalAdded > 0) {
                    sb.append("已导入 ").append(finalAdded).append(" 个地点到地图");
                } else {
                    sb.append("未新增地点");
                }
                if (finalSkipped > 0) {
                    sb.append("（跳过 ").append(finalSkipped).append(" 个已有）");
                }
                if (!finalFailed.isEmpty()) {
                    sb.append("；未能定位：").append(TextUtils.join("、", finalFailed));
                }
                Snackbar.make(btnImport, sb.toString(), Snackbar.LENGTH_LONG)
                        .setAction("去地图查看", v -> {
                            Intent intent = new Intent(this, MainActivity.class);
                            intent.putExtra(MainActivity.EXTRA_TARGET_TAB, MainActivity.TAB_MAP);
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            startActivity(intent);
                            finish();
                        })
                        .show();
            });
        });
    }
}
