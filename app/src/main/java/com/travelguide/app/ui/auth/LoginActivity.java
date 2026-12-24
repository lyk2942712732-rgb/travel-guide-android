package com.travelguide.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.model.User;
import com.travelguide.app.ui.main.MainActivity;
import com.travelguide.app.util.ImageStorageUtil;

public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilUsername, tilPassword;
    private TextInputEditText etUsername, etPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Auto-enter main screen if user session is already active
        if (SessionManager.isLoggedIn(this)) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_login);

        ImageView ivHero = findViewById(R.id.ivLoginHero);
        if (ivHero != null) {
            ImageStorageUtil.loadImage(this, ivHero,
                    "https://store.is.autonavi.com/showpic/05b0e6e576cf50058e6e2fad7e7dacdc",
                    R.drawable.bg_photo_placeholder);
        }

        tilUsername = findViewById(R.id.tilUsername);
        tilPassword = findViewById(R.id.tilPassword);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        MaterialButton btnLogin = findViewById(R.id.btnLogin);
        TextView tvFillDemo = findViewById(R.id.tvFillDemo);
        TextView tvGoRegister = findViewById(R.id.tvGoRegister);

        btnLogin.setOnClickListener(v -> attemptLogin());
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                attemptLogin();
                return true;
            }
            return false;
        });

        tvFillDemo.setOnClickListener(v -> {
            etUsername.setText("demo");
            etPassword.setText("123456");
            tilUsername.setError(null);
            tilPassword.setError(null);
            attemptLogin();
        });

        tvGoRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void attemptLogin() {
        tilUsername.setError(null);
        tilPassword.setError(null);

        String username = etUsername.getText() == null ? "" : etUsername.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();

        if (TextUtils.isEmpty(username)) {
            tilUsername.setError("请输入账号");
            return;
        }
        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("请输入密码");
            return;
        }
        if (password.length() < 6) {
            tilPassword.setError("密码长度不能少于 6 位");
            return;
        }

        User user = TravelDbHelper.getInstance(this).authenticate(username, password);
        if (user == null) {
            tilPassword.setError("账号不存在或密码错误");
            return;
        }

        SessionManager.setCurrentUserId(this, user.id);
        Toast.makeText(this, "欢迎回来，" + user.nickname, Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
