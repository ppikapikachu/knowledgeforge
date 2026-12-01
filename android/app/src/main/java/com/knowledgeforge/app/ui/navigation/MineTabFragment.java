package com.knowledgeforge.app.ui.navigation;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.knowledgeforge.app.R;
import com.knowledgeforge.app.network.ApiCallExecutor;
import com.knowledgeforge.app.network.ApiClient;
import com.knowledgeforge.app.network.callback.ApiCallback;
import com.knowledgeforge.app.network.model.ApiException;
import com.knowledgeforge.app.network.model.UserInfo;

/**
 * KnowledgeForge「我的」Tab 根页面。
 *
 * 页面只承载当前已经明确要做的功能：
 * 1. 展示用户头像、昵称和用户 ID；
 * 2. 展示练习记录、收藏、错题本、学习报告四个快捷入口（业务页尚未接入时只提示）；
 * 3. 展示“我的评论”“意见反馈”“关于我们”三个功能条目；
 * 4. 顶部通知入口当前只保留交互提示，实际通知列表待通知模块接入后再导航；
 * 5. 设置和关于我们使用当前 Mine Tab 的子导航页面。
 *
 * 特意不在本页面展示学习统计卡、数据备份、会员、VIP 或退出登录。
 * 退出登录集中放在 SettingsFragment 中。
 */
public class MineTabFragment extends Fragment {

    /** 用户昵称文本：优先显示后端 nickname，没有昵称时回退 account。 */
    private TextView tvNickname;

    /** 用户 ID 文本：使用当前用户接口返回的 id。 */
    private TextView tvUserId;

    /** 头像控件：当前使用项目已有的默认头像插画，后续有头像上传功能再替换。 */
    private ImageView ivAvatar;

    /** 标记 View 是否仍然有效，防止异步请求回调更新已经销毁的页面。 */
    private boolean viewReady;

    /**
     * 创建“我的”页面布局。
     * 具体布局细节放在 fragment_mine_tab.xml，便于后续调整 UI 而不改业务逻辑。
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mine_tab, container, false);
    }

    /**
     * 视图创建完成后执行初始化：
     * 绑定控件、注册入口点击事件，并从后端读取当前用户资料。
     */
    @Override
    public void onViewCreated(@NonNull View root, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(root, savedInstanceState);
        viewReady = true;
        bindViews(root);
        bindClickEvents(root);
        loadCurrentUser();
    }

    /** 视图销毁时取消 UI 更新资格；网络回调即使迟到也不会碰旧 View。 */
    @Override
    public void onDestroyView() {
        viewReady = false;
        tvNickname = null;
        tvUserId = null;
        ivAvatar = null;
        super.onDestroyView();
    }

    /** 将 XML 控件绑定到成员变量，并设置默认用户展示。 */
    private void bindViews(View root) {
        tvNickname = root.findViewById(R.id.tvMineNickname);
        tvUserId = root.findViewById(R.id.tvMineUserId);
        ivAvatar = root.findViewById(R.id.ivMineAvatar);

        // 未拿到服务端资料前使用友好占位文案，不伪造用户账号或 ID。
        tvNickname.setText("KnowledgeForge 用户");
        tvUserId.setText("ID：加载中");
        ivAvatar.setImageResource(R.drawable.illust_avatar);
    }

    /**
     * 为当前已经实现或明确保留的入口绑定行为。
     * 未实现的业务入口不跳转到空页面，只通过 Toast 明确告知暂未接入。
     */
    private void bindClickEvents(View root) {
        // 通知中心尚无后端消息列表接口，因此暂时不打开一个空白页面。
        root.findViewById(R.id.btnMineNotifications).setOnClickListener(v ->
                showNotImplemented("通知中心暂未接入，后续将支持系统通知和评论回复通知"));

        // 设置页面已实现，进入 Mine Tab 子导航。
        root.findViewById(R.id.btnMineSettings).setOnClickListener(v -> navigate(R.id.action_mineFragment_to_mineSettingsFragment));

        // 以下四个快捷入口目前只完成我的页面展示，不提前创建未实现的业务页面。
        root.findViewById(R.id.shortcutPracticeRecords).setOnClickListener(v ->
                showNotImplemented("练习记录请使用底部“记录”页面"));
        root.findViewById(R.id.shortcutFavorites).setOnClickListener(v ->
                showNotImplemented("我的收藏功能暂未接入"));
        root.findViewById(R.id.shortcutWrongBook).setOnClickListener(v ->
                showNotImplemented("错题本功能暂未接入"));
        root.findViewById(R.id.shortcutLearningReport).setOnClickListener(v ->
                showNotImplemented("学习报告功能暂未接入"));

        // “我的评论”模块尚未完成评论列表/回复列表接口，先保留入口样式，不执行页面跳转。
        root.findViewById(R.id.rowMineComments).setOnClickListener(v ->
                showNotImplemented("我的评论功能暂未接入"));

        // 意见反馈先做本地填写弹窗，不向后端发送数据。
        root.findViewById(R.id.rowMineFeedback).setOnClickListener(v -> showFeedbackDialog());

        // 关于我们是本次需要实现的静态介绍页面。
        root.findViewById(R.id.rowMineAbout).setOnClickListener(v ->
                navigate(R.id.action_mineFragment_to_mineAboutFragment));
    }

    /**
     * 请求当前登录用户资料。
     * 使用项目现有 UserApiService 与 ApiCallExecutor，不新增网络框架或重复 Token 逻辑。
     */
    private void loadCurrentUser() {
        ApiCallExecutor.enqueue(
                ApiClient.getInstance(requireContext().getApplicationContext())
                        .getUserApiService().getCurrentUser(),
                new ApiCallback<UserInfo>() {
                    @Override
                    public void onSuccess(UserInfo user) {
                        if (!canUpdateView() || user == null) {
                            return;
                        }

                        // 优先使用昵称；昵称为空时展示账号，确保不会出现空白名称。
                        String displayName = user.getNickname();
                        if (displayName == null || displayName.trim().isEmpty()) {
                            displayName = user.getAccount();
                        }
                        if (displayName == null || displayName.trim().isEmpty()) {
                            displayName = "KnowledgeForge 用户";
                        } else {
                            displayName = displayName.trim();
                        }

                        tvNickname.setText(displayName);
                        tvUserId.setText("ID：" + user.getId());
                    }

                    @Override
                    public void onError(ApiException error) {
                        // 当前用户资料加载失败不影响“我的”页面其他入口。
                        if (!canUpdateView()) {
                            return;
                        }
                        tvNickname.setText("KnowledgeForge 用户");
                        tvUserId.setText("ID：暂不可用");
                    }
                }
        );
    }

    /** 判断 Fragment 是否仍附着且当前视图控件仍然存在。 */
    private boolean canUpdateView() {
        return isAdded() && viewReady && tvNickname != null && tvUserId != null;
    }

    /** 统一执行 Mine Tab 子页面导航，避免重复写 NavController 获取逻辑。 */
    private void navigate(int actionId) {
        if (!isAdded()) {
            return;
        }
        NavController controller = NavHostFragment.findNavController(this);
        if (controller.getCurrentDestination() != null
                && controller.getCurrentDestination().getId() == R.id.mineFragment) {
            controller.navigate(actionId);
        }
    }

    /** 暂未实现的业务入口统一给出提示，不创建无内容的假页面。 */
    private void showNotImplemented(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 显示意见反馈弹窗。
     * 当前仅收集用户在弹窗中的输入并做本地提示，不调用后端、不声称已经发送。
     */
    private void showFeedbackDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_mine_feedback, null, false);

        TextInputLayout contentLayout = dialogView.findViewById(R.id.inputFeedbackContentLayout);
        EditText etContent = dialogView.findViewById(R.id.etFeedbackContent);
        EditText etContact = dialogView.findViewById(R.id.etFeedbackContact);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("意见反馈")
                .setMessage("告诉我们你遇到的问题，或希望增加的功能。")
                .setView(dialogView)
                .setNegativeButton("取消", (d, which) -> d.dismiss())
                .setPositiveButton("提交", null)
                .create();

        // 自定义 PositiveButton 点击逻辑，只有填写内容后才给出本地确认。
        dialog.setOnShowListener(ignored -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String content = etContent.getText() == null
                            ? "" : etContent.getText().toString().trim();
                    String contact = etContact.getText() == null
                            ? "" : etContact.getText().toString().trim();

                    if (TextUtils.isEmpty(content)) {
                        contentLayout.setError("请填写反馈内容");
                        etContent.requestFocus();
                        return;
                    }

                    contentLayout.setError(null);
                    // 目前只完成输入交互，不存储、不发送，避免用户误以为反馈已到达服务器。
                    Toast.makeText(requireContext(),
                            TextUtils.isEmpty(contact)
                                    ? "反馈内容已填写（当前版本暂未接入发送功能）"
                                    : "反馈内容和联系方式已填写（当前版本暂未接入发送功能）",
                            Toast.LENGTH_LONG).show();
                    dialog.dismiss();
                }));

        dialog.show();
    }
}
