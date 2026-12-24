package com.travelguide.app.ui.profile;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.User;
import com.travelguide.app.ui.auth.LoginActivity;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.ui.route.SavedRoutesActivity;
import com.travelguide.app.util.ImageStorageUtil;

public class ProfileFragment extends Fragment {

    private static final int REQ_PICK_AVATAR = 3001;

    private ImageView ivAvatar;
    private TextView tvNickname, tvUsername, tvBio;
    private TextView tvFavoritesCount, tvRoutesCount, tvNotesCount, tvMarkersCount, tvAiStatus;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        ivAvatar = view.findViewById(R.id.ivAvatar);
        tvNickname = view.findViewById(R.id.tvNickname);
        tvUsername = view.findViewById(R.id.tvUsername);
        tvBio = view.findViewById(R.id.tvBio);
        tvFavoritesCount = view.findViewById(R.id.tvTileFavoritesCount);
        tvRoutesCount = view.findViewById(R.id.tvTileRoutesCount);
        tvNotesCount = view.findViewById(R.id.tvTileNotesCount);
        tvMarkersCount = view.findViewById(R.id.tvTileMarkersCount);
        tvAiStatus = view.findViewById(R.id.tvAiStatus);

        view.findViewById(R.id.avatarContainer).setOnClickListener(v -> pickAvatarFromGallery());
        view.findViewById(R.id.btnEditProfile).setOnClickListener(v -> showEditProfileDialog());

        // 2x3 Bento Square Grid actions
        view.findViewById(R.id.tileFavorites).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FavoritesActivity.class)));

        view.findViewById(R.id.tileSavedRoutes).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SavedRoutesActivity.class)));

        view.findViewById(R.id.tileMyNotes).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToNotesTabMine();
            }
        });

        view.findViewById(R.id.tileMapMarkers).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).switchToMapTab();
            }
        });

        view.findViewById(R.id.itemAiConfig).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AiConfigActivity.class)));

        view.findViewById(R.id.tileAvatarProfile).setOnClickListener(v -> {
            String[] opts = {"从相册更换本地头像", "修改昵称与个人简介"};
            new AlertDialog.Builder(requireContext())
                    .setTitle("头像与个人资料")
                    .setItems(opts, (d, which) -> {
                        if (which == 0) pickAvatarFromGallery();
                        else showEditProfileDialog();
                    })
                    .show();
        });

        view.findViewById(R.id.btnLogout).setOnClickListener(v -> confirmLogout());

        refreshProfile();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshProfile();
    }

    public void refreshProfile() {
        if (!isAdded() || getContext() == null) return;
        User user = SessionManager.getCurrentUser(requireContext());
        if (user == null) return;

        tvNickname.setText(user.nickname);
        tvUsername.setText("账号：" + user.username);
        tvBio.setText(TextUtils.isEmpty(user.bio) ? "热爱旅行，记录沿途风景" : user.bio);
        ImageStorageUtil.loadCircleAvatar(requireContext(), ivAvatar, user.avatarPath);

        TravelDbHelper db = TravelDbHelper.getInstance(requireContext());
        tvFavoritesCount.setText(String.valueOf(db.countFavorites(user.id)));
        tvRoutesCount.setText(String.valueOf(db.countSavedRoutes(user.id)));
        tvNotesCount.setText(String.valueOf(db.countMyNotes(user.id)));
        tvMarkersCount.setText(String.valueOf(db.countMarkers(user.id)));

        String apiKey = db.getSetting("ai_api_key", "");
        String model = db.getSetting("ai_model", "deepseek-flash");
        String proto = db.getSetting("ai_protocol", "openai");
        String protoTag = "anthropic".equalsIgnoreCase(proto) ? "Anthropic" : "OpenAI";
        tvAiStatus.setText(TextUtils.isEmpty(apiKey) ? "本地规则引擎" : (protoTag + " · " + model));
    }

    private void pickAvatarFromGallery() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_PICK_AVATAR);
        } catch (Exception e) {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            startActivityForResult(Intent.createChooser(fallback, "选择本地头像"), REQ_PICK_AVATAR);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_AVATAR && resultCode == Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null || getContext() == null) return;
            String savedPath = ImageStorageUtil.copyImageToInternal(requireContext(), uri, "avatars");
            if (savedPath != null) {
                long uid = SessionManager.getCurrentUserId(requireContext());
                TravelDbHelper.getInstance(requireContext()).updateUserAvatar(uid, savedPath);
                refreshProfile();
                Toast.makeText(requireContext(), "本地头像已更新并持久化保存", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(requireContext(), "头像读取失败，请更换图片重试", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showEditProfileDialog() {
        User user = SessionManager.getCurrentUser(requireContext());
        if (user == null) return;

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etNick = new EditText(requireContext());
        etNick.setHint("请输入新昵称");
        etNick.setText(user.nickname);
        etNick.setSingleLine(true);

        EditText etBio = new EditText(requireContext());
        etBio.setHint("个性签名（选填）");
        etBio.setText(user.bio);

        container.addView(etNick);
        container.addView(etBio);

        new AlertDialog.Builder(requireContext())
                .setTitle("修改个人信息")
                .setView(container)
                .setPositiveButton("保存", (d, w) -> {
                    String newNick = etNick.getText().toString().trim();
                    String newBio = etBio.getText().toString().trim();
                    if (TextUtils.isEmpty(newNick)) {
                        Toast.makeText(requireContext(), "昵称不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    TravelDbHelper.getInstance(requireContext()).updateUserProfile(user.id, newNick, newBio);
                    refreshProfile();
                    Toast.makeText(requireContext(), "个人信息已保存", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(requireContext())
                .setTitle("退出登录")
                .setMessage("退出后您的数据仍安全保存在本地数据库中，下次登录即可恢复。确定退出吗？")
                .setPositiveButton("确定退出", (d, w) -> {
                    SessionManager.logout(requireContext());
                    Intent intent = new Intent(requireContext(), LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    requireActivity().finish();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
