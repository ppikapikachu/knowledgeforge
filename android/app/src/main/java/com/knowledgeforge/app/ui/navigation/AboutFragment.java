package com.knowledgeforge.app.ui.navigation;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.knowledgeforge.app.R;

/**
 * KnowledgeForge「关于我们」页面。
 * 这是静态介绍页面，不请求后端。产品介绍、愿景与功能说明是 App 内展示文案，
 * 后续如有正式运营资料，可直接替换 XML 文案，不影响导航和其他模块。
 */
public class AboutFragment extends Fragment {

    /** 当前安装包版本号文本，尽量从 PackageManager 动态读取。 */
    private TextView tvVersion;

    /** 创建关于我们页面。 */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_about, container, false);
    }

    /** 绑定返回按钮并展示安装包版本信息。 */
    @Override
    public void onViewCreated(@NonNull View root, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(root, savedInstanceState);
        root.findViewById(R.id.btnAboutBack).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
        tvVersion = root.findViewById(R.id.tvAboutVersion);
        tvVersion.setText("版本 " + readVersionName());
    }

    /** 从 PackageManager 获取当前 App 的真实 versionName，读取失败时使用安全占位值。 */
    private String readVersionName() {
        try {
            PackageInfo info = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0);
            return info.versionName == null ? "未知" : info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "未知";
        }
    }
}
