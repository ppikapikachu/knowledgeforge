package com.knowledgeforge.app.ui.navigation;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.knowledgeforge.app.R;
import com.knowledgeforge.app.network.ApiClient;
import com.knowledgeforge.app.network.api.UserApiService;
import com.knowledgeforge.app.network.model.ApiResponse;
import com.knowledgeforge.app.network.model.UserLogoutRequest;
import com.knowledgeforge.app.ui.login.LoginActivity;

import java.io.File;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * KnowledgeForge 设置页面。
 *
 * 本页面提供常见学习类 App 的基础偏好设置：
 * - 系统通知、评论回复通知、每日练习提醒、答题震动反馈：保存为本地偏好；
 * - 清理缓存：仅清理应用 cache 目录，不触碰 Token、账号或练习数据；
 * - 用户协议/隐私政策：当前没有正式文档，暂时只提示待接入；
 * - 关于我们：进入本项目的静态介绍页面；
 * - 退出登录：调用后端 logout 接口撤销当前 Refresh Token，并清除本地会话。
 *
 * 注意：通知开关目前只保存偏好值。真正的系统推送需要后续接入推送服务/通知接口。
 */
public class SettingsFragment extends Fragment {

    /** 设置偏好文件名；与登录 Token 的 kf_session 文件完全分离。 */
    private static final String PREF_NAME = "kf_app_settings";

    /** 系统通知开关的本地保存键。 */
    private static final String KEY_SYSTEM_NOTIFICATION = "system_notification_enabled";
    /** 评论回复通知开关的本地保存键。 */
    private static final String KEY_COMMENT_NOTIFICATION = "comment_notification_enabled";
    /** 每日练习提醒开关的本地保存键。 */
    private static final String KEY_DAILY_PRACTICE_REMINDER = "daily_practice_reminder_enabled";
    /** 答题震动反馈开关的本地保存键。 */
    private static final String KEY_ANSWER_VIBRATION = "answer_vibration_enabled";

    /** 当前页面的本地设置 SharedPreferences。 */
    private SharedPreferences preferences;

    /** 当前页面标题下显示的用户账号。 */
    private TextView tvAccount;

    /** 当前退出请求是否已经开始，避免用户连续点击发起多次登出。 */
    private boolean logoutStarted;

    /** 创建设置页面布局。 */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    /** 绑定视图、恢复本地开关状态并注册设置项交互。 */
    @Override
    public void onViewCreated(@NonNull View root, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(root, savedInstanceState);
        preferences = requireContext().getSharedPreferences(PREF_NAME, android.content.Context.MODE_PRIVATE);
        bindHeader(root);
        bindNotificationSwitches(root);
        bindGeneralActions(root);
        bindAccountActions(root);
    }

    /** 设置顶部返回按钮和当前账号文案。 */
    private void bindHeader(View root) {
        root.findViewById(R.id.btnSettingsBack).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
        tvAccount = root.findViewById(R.id.tvSettingsAccount);

        // 不在设置页读取或展示任何 Token；这里只显示通用登录状态说明。
        tvAccount.setText("当前账号已登录 · 会话安全保护中");
    }

    /** 初始化通知/练习偏好开关，并将用户操作保存到本地。 */
    private void bindNotificationSwitches(View root) {
        bindSwitch(root.findViewById(R.id.switchSystemNotification),
                KEY_SYSTEM_NOTIFICATION, true);
        bindSwitch(root.findViewById(R.id.switchCommentNotification),
                KEY_COMMENT_NOTIFICATION, true);
        bindSwitch(root.findViewById(R.id.switchDailyReminder),
                KEY_DAILY_PRACTICE_REMINDER, false);
        bindSwitch(root.findViewById(R.id.switchAnswerVibration),
                KEY_ANSWER_VIBRATION, true);
    }

    /**
     * 为单个 SwitchMaterial 绑定偏好值。
     * @param switchView 开关控件
     * @param key       SharedPreferences 保存键
     * @param defaultOn 首次打开时的默认状态
     */
    private void bindSwitch(SwitchMaterial switchView, String key, boolean defaultOn) {
        switchView.setChecked(preferences.getBoolean(key, defaultOn));
        switchView.setOnCheckedChangeListener((buttonView, isChecked) ->
                preferences.edit().putBoolean(key, isChecked).apply());
    }

    /** 绑定缓存、协议、关于我们等通用设置项。 */
    private void bindGeneralActions(View root) {
        root.findViewById(R.id.rowSettingsClearCache).setOnClickListener(v -> showClearCacheDialog());
        root.findViewById(R.id.rowSettingsUserAgreement).setOnClickListener(v ->
                Toast.makeText(requireContext(), "用户协议页面暂未接入", Toast.LENGTH_SHORT).show());
        root.findViewById(R.id.rowSettingsPrivacy).setOnClickListener(v ->
                Toast.makeText(requireContext(), "隐私政策页面暂未接入", Toast.LENGTH_SHORT).show());
        root.findViewById(R.id.rowSettingsAbout).setOnClickListener(v ->
                NavHostFragment.findNavController(this)
                        .navigate(R.id.action_mineSettingsFragment_to_mineAboutFragment));
    }

    /** 绑定退出登录按钮。 */
    private void bindAccountActions(View root) {
        root.findViewById(R.id.btnSettingsLogout).setOnClickListener(v -> showLogoutConfirmDialog());
    }

    /** 展示清理缓存确认弹窗，避免误触。 */
    private void showClearCacheDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("清理缓存")
                .setMessage("将清理临时缓存文件，不会删除账号、登录状态、练习记录或答题数据。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清理", (dialog, which) -> {
                    long clearedBytes = clearAppCache();
                    Toast.makeText(requireContext(),
                            "缓存已清理（约 " + formatBytes(clearedBytes) + "）",
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    /**
     * 清理应用内部/外部 cache 目录。
     * 只处理 getCacheDir()/getExternalCacheDir()，不删除 files、databases、SharedPreferences。
     * @return 成功删除的文件总字节数
     */
    private long clearAppCache() {
        long deleted = deleteChildren(requireContext().getCacheDir());
        File externalCache = requireContext().getExternalCacheDir();
        if (externalCache != null) {
            deleted += deleteChildren(externalCache);
        }
        return deleted;
    }

    /** 递归删除指定缓存目录下的子项，目录本身保留。 */
    private long deleteChildren(File directory) {
        if (directory == null || !directory.exists() || !directory.isDirectory()) {
            return 0L;
        }
        long deletedBytes = 0L;
        File[] children = directory.listFiles();
        if (children == null) {
            return 0L;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                deletedBytes += deleteChildren(child);
            }
            long length = child.length();
            if (child.delete()) {
                deletedBytes += length;
            }
        }
        return deletedBytes;
    }

    /** 将缓存字节数转换为用户更容易理解的单位。 */
    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1024.0);
        return String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    /** 退出前二次确认，避免用户误退出。 */
    private void showLogoutConfirmDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("退出登录")
                .setMessage("确定退出当前账号吗？退出后需要重新登录才能继续使用。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("退出登录", (dialog, which) -> performLogout())
                .show();
    }

    /**
     * 执行退出登录：
     * 1. 读取当前 Refresh Token；
     * 2. 异步请求后端撤销该设备/会话的 Refresh Token；
     * 3. 不等待网络结果，立即清空本地 Token 并回到登录页，避免弱网下卡住；
     * 4. 请求体带 Refresh Token，Authorization 显式带当前 Access Token，故清本地会话后请求仍可发出。
     */
    private void performLogout() {
        if (logoutStarted || !isAdded()) {
            return;
        }
        logoutStarted = true;

        ApiClient apiClient = ApiClient.getInstance(requireContext().getApplicationContext());
        String refreshToken = apiClient.getTokenStorage().getRefreshToken();
        String accessToken = apiClient.getTokenStorage().getAccessToken();

        // 服务器撤销请求属于尽力而为；即使网络不可用，也必须完成本地退出。
        if (refreshToken != null && !refreshToken.trim().isEmpty()) {
            try {
                UserApiService service = apiClient.getUserApiService();
                String authorization = (accessToken == null || accessToken.trim().isEmpty())
                        ? null : "Bearer " + accessToken;
                service.logoutWithAuthorization(authorization, new UserLogoutRequest(refreshToken))
                        .enqueue(new Callback<ApiResponse<Void>>() {
                            @Override
                            public void onResponse(Call<ApiResponse<Void>> call,
                                                   Response<ApiResponse<Void>> response) {
                                // 本地会话已清理；这里不再操作界面。
                            }

                            @Override
                            public void onFailure(Call<ApiResponse<Void>> call, Throwable t) {
                                // 网络失败不阻止本地退出；服务端 Refresh Token 会自然过期。
                            }
                        });
            } catch (Exception ignored) {
                // API 初始化/请求创建异常不应阻止用户退出本地账号。
            }
        }

        // 无论服务器是否可用，主动退出都立即清除本地 Session。
        apiClient.getTokenStorage().clearSession();
        Toast.makeText(requireContext(), "已退出登录", Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(requireActivity(), LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}
