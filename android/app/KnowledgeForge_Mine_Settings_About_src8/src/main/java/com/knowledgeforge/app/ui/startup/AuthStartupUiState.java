package com.knowledgeforge.app.ui.startup;

/** 启动页展示状态，不包含 Token 或密码等敏感信息。 */
public final class AuthStartupUiState {

    public static final int CHECKING = 0;
    public static final int AUTHENTICATED = 1;
    public static final int LOGIN_REQUIRED = 2;
    public static final int TEMPORARY_ERROR = 3;

    private final int status;
    private final String message;

    public AuthStartupUiState(int status, String message) {
        this.status = status;
        this.message = message;
    }

    public int getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
