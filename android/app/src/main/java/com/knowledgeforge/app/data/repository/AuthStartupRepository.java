package com.knowledgeforge.app.data.repository;

import com.knowledgeforge.app.data.local.TokenStorage;
import com.knowledgeforge.app.network.auth.AuthSessionEventManager;
import com.knowledgeforge.app.network.auth.TokenRefreshManager;
import com.knowledgeforge.app.network.model.ApiException;

/**
 * App 启动时的登录会话恢复仓库。
 *
 * <p>只负责判断本地会话是否可以直接使用，或是否需要通过现有 Refresh Token 恢复。
 * 不负责页面跳转，也不保存密码。</p>
 */
public final class AuthStartupRepository {

    /** Access Token 距离过期不足 60 秒时提前刷新，避免刚进入首页就过期。 */
    private static final long EXPIRY_SAFETY_WINDOW_MS = 60_000L;

    private final TokenStorage tokenStorage;
    private final TokenRefreshManager tokenRefreshManager;

    public AuthStartupRepository(
            TokenStorage tokenStorage,
            TokenRefreshManager tokenRefreshManager
    ) {
        if (tokenStorage == null || tokenRefreshManager == null) {
            throw new IllegalArgumentException("TokenStorage 和 TokenRefreshManager 不能为空");
        }
        this.tokenStorage = tokenStorage;
        this.tokenRefreshManager = tokenRefreshManager;
    }

    /**
     * 恢复登录状态。
     *
     * 1. 没有任何 Token：进入登录页。
     * 2. Access Token 距离过期超过安全窗口：直接进入首页，不额外请求 /users/me。
     * 3. Access Token 即将过期/已过期：复用 TokenRefreshManager 刷新。
     * 4. Refresh Token 明确失效：TokenRefreshManager 会清除令牌并发送会话失效事件。
     * 5. 断网、超时或服务器临时错误：保留 Token，通知启动页显示重试入口。
     */
    public void restoreSession(Callback callback) {
        if (callback == null) {
            return;
        }

        String accessToken = tokenStorage.getAccessToken();
        String refreshToken = tokenStorage.getRefreshToken();

        if (isEmpty(accessToken) && isEmpty(refreshToken)) {
            callback.onLoginRequired();
            return;
        }

        long expiresAt = tokenStorage.getAccessTokenExpiresAt();
        long now = System.currentTimeMillis();

        // Token 存在且还有足够的有效期时，启动过程不等待网络。
        if (!isEmpty(accessToken)
                && expiresAt > 0L
                && expiresAt - now > EXPIRY_SAFETY_WINDOW_MS) {
            AuthSessionEventManager.markAuthenticated();
            callback.onAuthenticated();
            return;
        }

        // 需要刷新时始终使用 ApiClient 中的全局 TokenRefreshManager。
        tokenRefreshManager.refreshForStartup(new TokenRefreshManager.RefreshCallback() {
            @Override
            public void onSuccess(String newAccessToken) {
                if (isEmpty(newAccessToken)) {
                    callback.onTemporaryError("服务器没有返回有效的登录凭证，请重试");
                    return;
                }

                // 清除可能残留的失效事件，确保启动成功后 MainActivity 不会立即跳登录页。
                AuthSessionEventManager.markAuthenticated();
                callback.onAuthenticated();
            }

            @Override
            public void onFailure(ApiException error) {
                // 40101 是服务器明确确认会话失效；只有这种情况进入登录页。
                if (error != null
                        && error.getApiCode() != null
                        && error.getApiCode() == TokenRefreshManager.API_CODE_UNAUTHENTICATED) {
                    callback.onLoginRequired();
                    return;
                }

                // 网络错误、HTTP 5xx 等不代表凭证失效，不能清除 Session。
                String message = error == null ? null : error.getMessage();
                if (isEmpty(message)) {
                    message = "暂时无法恢复登录状态，请检查网络后重试";
                }
                callback.onTemporaryError(message);
            }
        });
    }

    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    /** 启动会话恢复的三种结果，由 Activity 决定显示哪个页面。 */
    public interface Callback {
        void onAuthenticated();
        void onLoginRequired();
        void onTemporaryError(String message);
    }
}
