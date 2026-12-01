package com.knowledgeforge.app.ui.startup;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.knowledgeforge.app.MainActivity;
import com.knowledgeforge.app.R;
import com.knowledgeforge.app.data.repository.AuthStartupRepository;
import com.knowledgeforge.app.network.ApiClient;
import com.knowledgeforge.app.ui.login.LoginActivity;

/**
 * App 启动入口。
 *
 * <p>先检查本地 Access Token 是否仍在有效期内；必要时通过 Refresh Token 恢复会话。
 * 页面不读取或保存密码。临时网络错误会显示重试入口，不会误删本地 Token。</p>
 */
public final class SplashActivity extends AppCompatActivity {

    private ProgressBar progressBar;
    private TextView tvStatus;
    private TextView tvError;
    private Button btnRetry;
    private Button btnLogin;

    private AuthStartupViewModel viewModel;
    private boolean navigating;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        bindViews();
        initViewModel();
        observeState();
        bindActions();

        // 旋转屏幕后复用原 ViewModel 状态，不会重新发起刷新请求。
        viewModel.startIfNeeded();
    }

    private void bindViews() {
        progressBar = findViewById(R.id.splashProgress);
        tvStatus = findViewById(R.id.tvSplashStatus);
        tvError = findViewById(R.id.tvSplashError);
        btnRetry = findViewById(R.id.btnSplashRetry);
        btnLogin = findViewById(R.id.btnSplashLogin);
    }

    private void initViewModel() {
        ApiClient apiClient = ApiClient.getInstance(getApplicationContext());
        AuthStartupRepository repository = new AuthStartupRepository(
                apiClient.getTokenStorage(),
                apiClient.getTokenRefreshManager());

        viewModel = new ViewModelProvider(
                this,
                new AuthStartupViewModelFactory(repository)
        ).get(AuthStartupViewModel.class);
    }

    private void observeState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null || navigating || isFinishing() || isDestroyed()) {
                return;
            }

            switch (state.getStatus()) {
                case AuthStartupUiState.CHECKING:
                    showChecking(state.getMessage());
                    break;
                case AuthStartupUiState.AUTHENTICATED:
                    openMain();
                    break;
                case AuthStartupUiState.LOGIN_REQUIRED:
                    openLogin();
                    break;
                case AuthStartupUiState.TEMPORARY_ERROR:
                    showTemporaryError(state.getMessage());
                    break;
                default:
                    showTemporaryError("启动失败，请重试");
                    break;
            }
        });
    }

    private void bindActions() {
        btnRetry.setOnClickListener(v -> viewModel.restoreSession());
        btnLogin.setOnClickListener(v -> openLogin());
    }

    private void showChecking(String message) {
        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setText(message == null ? "正在检查登录状态…" : message);
        tvError.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);
        btnLogin.setVisibility(View.GONE);
    }

    /** 临时网络故障不代表登录已失效：保留 Token 并提供重试/手动登录选择。 */
    private void showTemporaryError(String message) {
        progressBar.setVisibility(View.GONE);
        tvStatus.setText("暂时无法恢复登录状态");
        tvError.setText(message == null ? "请检查网络连接后重试" : message);
        tvError.setVisibility(View.VISIBLE);
        btnRetry.setVisibility(View.VISIBLE);
        btnLogin.setVisibility(View.VISIBLE);
    }

    private void openMain() {
        if (navigating || isFinishing() || isDestroyed()) {
            return;
        }
        navigating = true;
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void openLogin() {
        if (navigating || isFinishing() || isDestroyed()) {
            return;
        }
        navigating = true;
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
