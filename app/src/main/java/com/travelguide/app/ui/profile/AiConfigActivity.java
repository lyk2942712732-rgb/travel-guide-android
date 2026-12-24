package com.travelguide.app.ui.profile;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.travelguide.app.R;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.service.AMapApiService;
import com.travelguide.app.service.LlmRouteService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class AiConfigActivity extends AppCompatActivity {

    private static final int INLINE_MODEL_LIMIT = 8;

    private TextInputEditText etBaseUrl, etModel, etApiKey, etAmapKey;
    private TextView tvEndpointPreview, tvModelsStatus, btnFetchModels;
    private ChipGroup cgApiProtocol, cgAvailableModels;
    private final List<String> fetchedModels = new ArrayList<>();
    private boolean updatingUrlProgrammatically = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_config);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        cgApiProtocol = findViewById(R.id.cgApiProtocol);
        etBaseUrl = findViewById(R.id.etBaseUrl);
        tvEndpointPreview = findViewById(R.id.tvEndpointPreview);
        etModel = findViewById(R.id.etModel);
        etApiKey = findViewById(R.id.etApiKey);
        etAmapKey = findViewById(R.id.etAmapKey);
        tvModelsStatus = findViewById(R.id.tvModelsStatus);
        btnFetchModels = findViewById(R.id.btnFetchModels);
        cgAvailableModels = findViewById(R.id.cgAvailableModels);

        TravelDbHelper db = TravelDbHelper.getInstance(this);
        String savedProtocol = db.getSetting("ai_protocol", LlmRouteService.PROTOCOL_OPENAI);
        if (LlmRouteService.PROTOCOL_ANTHROPIC.equalsIgnoreCase(savedProtocol)) {
            cgApiProtocol.check(R.id.chipProtocolAnthropic);
        } else {
            cgApiProtocol.check(R.id.chipProtocolOpenAi);
        }

        etBaseUrl.setText(db.getSetting("ai_base_url", "https://api.deepseek.com/v1/chat/completions"));
        etModel.setText(db.getSetting("ai_model", "deepseek-flash"));
        etApiKey.setText(db.getSetting("ai_api_key", ""));
        etAmapKey.setText(db.getSetting("amap_web_key", AMapApiService.DEFAULT_AMAP_KEY));
        updateEndpointPreview();

        cgApiProtocol.setOnCheckedChangeListener((group, checkedId) -> {
            String proto = getSelectedProtocol();
            String curUrl = etBaseUrl.getText() == null ? "" : etBaseUrl.getText().toString().trim();
            if (!curUrl.isEmpty()) {
                // Smoothly convert known endpoints when toggling protocol (e.g. DeepSeek OpenAI <-> Anthropic)
                String converted = LlmRouteService.normalizeChatEndpoint(curUrl, proto);
                updatingUrlProgrammatically = true;
                etBaseUrl.setText(converted);
                updatingUrlProgrammatically = false;
            }
            updateEndpointPreview();
        });

        etBaseUrl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateEndpointPreview();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        etModel.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshModelChipHighlights();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.btnPresetDeepSeek).setOnClickListener(v -> {
            String proto = getSelectedProtocol();
            String url = LlmRouteService.PROTOCOL_ANTHROPIC.equals(proto)
                    ? "https://api.deepseek.com/anthropic/v1/messages"
                    : "https://api.deepseek.com/v1/chat/completions";
            applyProviderTemplate(url, "deepseek-flash", proto, true);
        });
        findViewById(R.id.btnPresetAnthropic).setOnClickListener(v ->
                applyProviderTemplate("https://api.anthropic.com/v1/messages",
                        "claude-3-5-sonnet-latest", LlmRouteService.PROTOCOL_ANTHROPIC, false));
        findViewById(R.id.btnPresetQwen).setOnClickListener(v ->
                applyProviderTemplate("https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
                        "qwen-plus", LlmRouteService.PROTOCOL_OPENAI, false));
        findViewById(R.id.btnPresetGlm).setOnClickListener(v ->
                applyProviderTemplate("https://open.bigmodel.cn/api/paas/v4/chat/completions",
                        "glm-4-flash", LlmRouteService.PROTOCOL_OPENAI, false));
        findViewById(R.id.btnPresetKimi).setOnClickListener(v ->
                applyProviderTemplate("https://api.moonshot.cn/v1/chat/completions",
                        "moonshot-v1-8k", LlmRouteService.PROTOCOL_OPENAI, false));

        btnFetchModels.setOnClickListener(v -> fetchLiveModels(true));

        MaterialButton btnSave = findViewById(R.id.btnSaveConfig);
        MaterialButton btnTest = findViewById(R.id.btnTestAi);

        btnSave.setOnClickListener(v -> {
            saveSettings();
            Toast.makeText(this, "配置已保存到本地数据库", Toast.LENGTH_SHORT).show();
            finish();
        });

        btnTest.setOnClickListener(v -> {
            saveSettings();
            btnTest.setEnabled(false);
            btnTest.setText("测试中...");
            LlmRouteService.LlmConfig cfg = readConfig();
            Executors.newSingleThreadExecutor().execute(() -> {
                String msg = LlmRouteService.testConnection(cfg);
                runOnUiThread(() -> {
                    btnTest.setEnabled(true);
                    btnTest.setText("测试连接");
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                });
            });
        });

        // Auto-load live model list on open when API Key is already configured
        if (!TextUtils.isEmpty(readConfig().apiKey)) {
            fetchLiveModels(false);
        }
    }

    private void applyProviderTemplate(String url, String defaultModel, String protocol, boolean autoFetchIfKeyPresent) {
        if (LlmRouteService.PROTOCOL_ANTHROPIC.equals(protocol)) {
            cgApiProtocol.check(R.id.chipProtocolAnthropic);
        } else {
            cgApiProtocol.check(R.id.chipProtocolOpenAi);
        }
        etBaseUrl.setText(url);
        etModel.setText(defaultModel);
        updateEndpointPreview();

        // Clear stale model chips from the previous provider immediately
        fetchedModels.clear();
        cgAvailableModels.removeAllViews();

        if (autoFetchIfKeyPresent && !TextUtils.isEmpty(readConfig().apiKey)) {
            fetchLiveModels(false);
        } else {
            tvModelsStatus.setText("已切换模板，请确认填入对应平台 API Key 后点「刷新模型列表」");
        }
    }

    private String getSelectedProtocol() {
        return cgApiProtocol.getCheckedChipId() == R.id.chipProtocolAnthropic
                ? LlmRouteService.PROTOCOL_ANTHROPIC
                : LlmRouteService.PROTOCOL_OPENAI;
    }

    private void updateEndpointPreview() {
        if (tvEndpointPreview == null) return;
        String raw = etBaseUrl.getText() == null ? "" : etBaseUrl.getText().toString().trim();
        String resolved = LlmRouteService.normalizeChatEndpoint(raw, getSelectedProtocol());
        tvEndpointPreview.setText("实际请求：POST " + resolved);
    }

    private void fetchLiveModels(boolean showToastOnFailure) {
        LlmRouteService.LlmConfig cfg = readConfig();
        if (TextUtils.isEmpty(cfg.apiKey)) {
            if (showToastOnFailure) {
                Toast.makeText(this, "请先填写 API Key 再拉取模型列表", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        btnFetchModels.setEnabled(false);
        btnFetchModels.setText("获取中...");
        tvModelsStatus.setText("正在从接口拉取实时模型列表...");

        Executors.newSingleThreadExecutor().execute(() -> {
            LlmRouteService.ModelListResult res = LlmRouteService.fetchAvailableModels(cfg);
            runOnUiThread(() -> {
                btnFetchModels.setEnabled(true);
                btnFetchModels.setText("刷新模型列表");
                tvModelsStatus.setText(res.message);
                if (res.success) {
                    fetchedModels.clear();
                    fetchedModels.addAll(res.models);
                    renderModelChips();
                    if (showToastOnFailure) {
                        Toast.makeText(this, res.message + "，点击即可切换", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    fetchedModels.clear();
                    cgAvailableModels.removeAllViews();
                    if (showToastOnFailure) {
                        Toast.makeText(this, res.message, Toast.LENGTH_LONG).show();
                    }
                }
            });
        });
    }

    private void renderModelChips() {
        cgAvailableModels.removeAllViews();
        if (fetchedModels.isEmpty()) return;

        String currentModel = etModel.getText() == null ? "" : etModel.getText().toString().trim();
        int showCount = Math.min(fetchedModels.size(), INLINE_MODEL_LIMIT);

        List<String> inlineList = new ArrayList<>(fetchedModels.subList(0, showCount));
        if (!currentModel.isEmpty() && fetchedModels.contains(currentModel) && !inlineList.contains(currentModel)) {
            inlineList.set(inlineList.size() - 1, currentModel);
        }

        for (String modelId : inlineList) {
            Chip chip = new Chip(this);
            chip.setText(modelId);
            chip.setTag(modelId);
            chip.setTextSize(12.5f);
            chip.setCheckable(false);
            styleModelChip(chip, modelId.equals(currentModel));
            chip.setOnClickListener(v -> selectModel(modelId));
            cgAvailableModels.addView(chip);
        }

        if (fetchedModels.size() > INLINE_MODEL_LIMIT) {
            Chip moreChip = new Chip(this);
            moreChip.setText("全部 " + fetchedModels.size() + " 个模型 ▾");
            moreChip.setTextSize(12f);
            moreChip.setChipBackgroundColorResource(R.color.accent_light);
            moreChip.setTextColor(getResources().getColor(R.color.accent));
            moreChip.setChipStrokeWidth(0f);
            moreChip.setOnClickListener(v -> showAllModelsPickerDialog());
            cgAvailableModels.addView(moreChip);
        }
    }

    private void selectModel(String modelId) {
        etModel.setText(modelId);
        etModel.setSelection(modelId.length());
        saveSettings();
        refreshModelChipHighlights();
        Toast.makeText(this, "已切换并保存模型：" + modelId, Toast.LENGTH_SHORT).show();
    }

    private void showAllModelsPickerDialog() {
        String[] arr = fetchedModels.toArray(new String[0]);
        String cur = etModel.getText() == null ? "" : etModel.getText().toString().trim();
        int checkedIdx = -1;
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equals(cur)) {
                checkedIdx = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("选择接口可用模型（共 " + arr.length + " 个）")
                .setSingleChoiceItems(arr, checkedIdx, (d, which) -> {
                    d.dismiss();
                    selectModel(arr[which]);
                    renderModelChips();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void refreshModelChipHighlights() {
        if (cgAvailableModels == null) return;
        String currentModel = etModel.getText() == null ? "" : etModel.getText().toString().trim();
        for (int i = 0; i < cgAvailableModels.getChildCount(); i++) {
            if (cgAvailableModels.getChildAt(i) instanceof Chip) {
                Chip chip = (Chip) cgAvailableModels.getChildAt(i);
                Object tag = chip.getTag();
                if (tag instanceof String) {
                    styleModelChip(chip, tag.equals(currentModel));
                }
            }
        }
    }

    private void styleModelChip(Chip chip, boolean active) {
        if (active) {
            chip.setChipBackgroundColorResource(R.color.primary);
            chip.setTextColor(getResources().getColor(R.color.white));
            chip.setChipStrokeWidth(0f);
        } else {
            chip.setChipBackgroundColorResource(R.color.bg_input);
            chip.setTextColor(getResources().getColor(R.color.text_primary));
            chip.setChipStrokeColorResource(R.color.divider);
            chip.setChipStrokeWidth(1.5f);
        }
    }

    private LlmRouteService.LlmConfig readConfig() {
        LlmRouteService.LlmConfig cfg = new LlmRouteService.LlmConfig();
        cfg.baseUrl = etBaseUrl.getText() == null ? "" : etBaseUrl.getText().toString().trim();
        cfg.model = etModel.getText() == null ? "" : etModel.getText().toString().trim();
        cfg.apiKey = etApiKey.getText() == null ? "" : etApiKey.getText().toString().trim();
        cfg.protocol = getSelectedProtocol();
        return cfg;
    }

    private void saveSettings() {
        TravelDbHelper db = TravelDbHelper.getInstance(this);
        LlmRouteService.LlmConfig cfg = readConfig();
        db.putSetting("ai_base_url", cfg.baseUrl);
        db.putSetting("ai_model", cfg.model);
        db.putSetting("ai_api_key", cfg.apiKey);
        db.putSetting("ai_protocol", cfg.protocol);
        String amapKey = etAmapKey.getText() == null ? "" : etAmapKey.getText().toString().trim();
        db.putSetting("amap_web_key", amapKey.isEmpty() ? AMapApiService.DEFAULT_AMAP_KEY : amapKey);
    }
}
