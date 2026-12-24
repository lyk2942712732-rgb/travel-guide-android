package com.travelguide.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.ui.main.MainActivity;

public class RegisterActivity extends AppCompatActivity {

    private TextInputLayout tilUsername, tilNickname, tilPassword, tilConfirm;
    private TextInputEditText etUsername, etNickname, etPassword, etConfirm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        tilUsername = findViewById(R.id.tilRegUsername);
        tilNickname = findViewById(R.id.tilRegNickname);
        tilPassword = findViewById(R.id.tilRegPassword);
        tilConfirm = findViewById(R.id.tilRegConfirm);

        etUsername = findViewById(R.id.etRegUsername);
        etNickname = findViewById(R.id.etRegNickname);
        etPassword = findViewById(R.id.etRegPassword);
        etConfirm = findViewById(R.id.etRegConfirm);

        MaterialButton btnRegister = findViewById(R.id.btnRegister);
        btnRegister.setOnClickListener(v -> attemptRegister());
        etConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                attemptRegister();
                return true;
            }
            return false;
        });
    }

    private void attemptRegister() {
        tilUsername.setError(null);
        tilNickname.setError(null);
        tilPassword.setError(null);
        tilConfirm.setError(null);

        String username = etUsername.getText() == null ? "" : etUsername.getText().toString().trim();
        String nickname = etNickname.getText() == null ? "" : etNickname.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();
        String confirm = etConfirm.getText() == null ? "" : etConfirm.getText().toString();

        if (TextUtils.isEmpty(username)) {
            tilUsername.setError("账号不能为空");
            return;
        }
        if (username.length() < 3 || username.length() > 20) {
            tilUsername.setError("账号长度需在 3 到 20 位之间");
            return;
        }
        if (TextUtils.isEmpty(nickname)) {
            tilNickname.setError("请输入用户昵称");
            return;
        }
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            tilPassword.setError("密码长度至少为 6 位");
            return;
        }
        if (!password.equals(confirm)) {
            tilConfirm.setError("两次输入的密码不一致");
            return;
        }

        TravelDbHelper db = TravelDbHelper.getInstance(this);
        if (db.isUsernameExists(username)) {
            tilUsername.setError("该账号已被注册，请更换用户名");
            return;
        }

        long userId = db.registerUser(username, password, nickname);
        if (userId <= 0) {
            Toast.makeText(this, "注册失败，请重试", Toast.LENGTH_SHORT).show();
            return;
        }

        SessionManager.setCurrentUserId(this, userId);
        Toast.makeText(this, "注册成功，已自动登录！", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
