package com.knowledgeforge.app.ui.startup;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.knowledgeforge.app.data.repository.AuthStartupRepository;

/**
 * 启动会话检查 ViewModel。
 *
 * <p>负责把 Repository 的恢复结果转换成页面状态。配置变化时 ViewModel 会保留，
 * 避免旋转屏幕导致重复启动刷新请求。</p>
 */
public final class AuthStartupViewModel extends ViewModel {

    private final AuthStartupRepository repository;
    private final MutableLiveData<AuthStartupUiState> uiState = new MutableLiveData<>();
    private boolean requestRunning;

    public AuthStartupViewModel(AuthStartupRepository repository) {
        this.repository = repository;
    }

    public LiveData<AuthStartupUiState> getUiState() {
        return uiState;
    }

    /**
     * Activity 首次创建时使用：只有还没有任何状态才发起检查。
     * 旋转屏幕后 ViewModel 会保留原状态，不会因为 Activity 重建而重复请求 Refresh 接口。
     */
    public void startIfNeeded() {
        if (uiState.getValue() == null) {
            restoreSession();
        }
    }

    /** 用户主动点击“重试”时重新执行会话恢复。 */
    public void restoreSession() {
        if (requestRunning) {
            return;
        }

        requestRunning = true;
        uiState.setValue(new AuthStartupUiState(
                AuthStartupUiState.CHECKING, "正在检查登录状态…"));

        repository.restoreSession(new AuthStartupRepository.Callback() {
            @Override
            public void onAuthenticated() {
                requestRunning = false;
                uiState.setValue(new AuthStartupUiState(
                        AuthStartupUiState.AUTHENTICATED, null));
            }

            @Override
            public void onLoginRequired() {
                requestRunning = false;
                uiState.setValue(new AuthStartupUiState(
                        AuthStartupUiState.LOGIN_REQUIRED, null));
            }

            @Override
            public void onTemporaryError(String message) {
                requestRunning = false;
                uiState.setValue(new AuthStartupUiState(
                        AuthStartupUiState.TEMPORARY_ERROR, message));
            }
        });
    }
}
