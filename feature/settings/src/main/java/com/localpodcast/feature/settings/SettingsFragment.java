package com.localpodcast.feature.settings;

import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.feature.settings.databinding.FragmentSettingsBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 设置页：下载配额、自动清理策略与"仅 Wi-Fi"自动下载。
 *
 * <p>设置项变更后立即生效并给出提示。
 */
@AndroidEntryPoint
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private SettingsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getPlaybackScene().observe(getViewLifecycleOwner(),
                this::renderPlaybackScene);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
            }
        });

        binding.quotaButton.setOnClickListener(v -> showQuotaDialog());
        binding.keepUnplayedButton.setOnClickListener(v -> showKeepUnplayedDialog());
        binding.deleteAfterDaysButton.setOnClickListener(v -> showDeleteAfterDaysDialog());
        binding.playbackSceneButton.setOnClickListener(v -> showPlaybackSceneDialog());
        binding.autoCleanupSwitch.setOnCheckedChangeListener((button, checked) ->
                viewModel.setAutoCleanupEnabled(checked));
        binding.wifiOnlySwitch.setOnCheckedChangeListener((button, checked) ->
                viewModel.setAutoDownloadWifiOnly(checked));
        binding.discoverEnabledSwitch.setOnCheckedChangeListener((button, checked) ->
                viewModel.setDiscoverEnabled(checked));
        binding.subscriptionNotificationsSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) {
                viewModel.setSubscriptionNotificationsEnabled(false);
                return;
            }
            AppNavigator navigator = getActivity() instanceof AppNavigator
                    ? (AppNavigator) getActivity() : null;
            if (navigator != null) {
                navigator.requestNotificationPermission(
                        () -> viewModel.setSubscriptionNotificationsEnabled(true));
            } else {
                viewModel.setSubscriptionNotificationsEnabled(true);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.reload();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    /** 渲染界面状态。 */
    private void render(SettingsUiState state) {
        if (binding == null || state == null) {
            return;
        }
        binding.quotaValue.setText(getString(R.string.feature_settings_quota_value,
                formatSize(state.getQuotaBytes())));
        binding.keepUnplayedValue.setText(getString(R.string.feature_settings_keep_unplayed,
                state.getKeepUnplayedCount()));
        binding.deleteAfterDaysValue.setText(getString(R.string.feature_settings_delete_after_days,
                state.getDeleteAfterDays()));
        if (binding.autoCleanupSwitch.isChecked() != state.isAutoCleanupEnabled()) {
            binding.autoCleanupSwitch.setChecked(state.isAutoCleanupEnabled());
        }
        if (binding.wifiOnlySwitch.isChecked() != state.isAutoDownloadWifiOnly()) {
            binding.wifiOnlySwitch.setChecked(state.isAutoDownloadWifiOnly());
        }
        if (binding.subscriptionNotificationsSwitch.isChecked()
                != state.isSubscriptionNotificationsEnabled()) {
            binding.subscriptionNotificationsSwitch.setChecked(
                    state.isSubscriptionNotificationsEnabled());
        }
        if (binding.discoverEnabledSwitch.isChecked() != state.isDiscoverEnabled()) {
            binding.discoverEnabledSwitch.setChecked(state.isDiscoverEnabled());
        }
    }

    /** 渲染当前播放场景。 */
    private void renderPlaybackScene(PlaybackScene scene) {
        if (binding == null) {
            return;
        }
        binding.playbackSceneValue.setText(sceneLabel(requireContext(), scene));
    }

    /** 选择播放场景。 */
    private void showPlaybackSceneDialog() {
        PlaybackScene[] scenes = PlaybackScene.values();
        CharSequence[] labels = new CharSequence[scenes.length];
        PlaybackScene current = viewModel.getPlaybackScene().getValue();
        int checked = 0;
        for (int i = 0; i < scenes.length; i++) {
            labels[i] = sceneOptionLabel(requireContext(), scenes[i]);
            if (scenes[i] == current) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_settings_section_playback_scene)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    viewModel.setPlaybackScene(scenes[which]);
                })
                .setNegativeButton(R.string.feature_settings_cancel, null)
                .show();
    }

    /** 播放场景短标签。 */
    public static String sceneLabel(Context context, PlaybackScene scene) {
        PlaybackScene target = PlaybackScene.normalize(scene);
        switch (target) {
            case COMMUTE:
                return context.getString(R.string.feature_settings_scene_commute);
            case BEDSIDE:
                return context.getString(R.string.feature_settings_scene_bedside);
            case WORKOUT:
                return context.getString(R.string.feature_settings_scene_workout);
            default:
                return context.getString(R.string.feature_settings_scene_none);
        }
    }

    /** 播放场景选项标签（含参数摘要）。 */
    private static String sceneOptionLabel(Context context, PlaybackScene scene) {
        PlaybackScene target = PlaybackScene.normalize(scene);
        switch (target) {
            case COMMUTE:
                return context.getString(R.string.feature_settings_scene_option_commute);
            case BEDSIDE:
                return context.getString(R.string.feature_settings_scene_option_bedside);
            case WORKOUT:
                return context.getString(R.string.feature_settings_scene_option_workout);
            default:
                return context.getString(R.string.feature_settings_scene_option_none);
        }
    }

    /** 选择存储配额。 */
    private void showQuotaDialog() {
        long[] presets = SettingsViewModel.QUOTA_PRESETS;
        CharSequence[] labels = new CharSequence[presets.length + 1];
        for (int i = 0; i < presets.length; i++) {
            labels[i] = formatSize(presets[i]);
        }
        labels[presets.length] = getString(R.string.feature_settings_custom_value);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_settings_quota)
                .setItems(labels, (dialog, which) -> {
                    if (which < presets.length) {
                        viewModel.setQuotaBytes(presets[which]);
                    } else {
                        showCustomQuotaDialog();
                    }
                })
                .setNegativeButton(R.string.feature_settings_cancel, null)
                .show();
    }

    /** 自定义配额（单位 MB）。 */
    private void showCustomQuotaDialog() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        FrameLayout container = new FrameLayout(requireContext());
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(padding, padding, padding, padding);
        container.addView(input);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_settings_quota)
                .setMessage(R.string.feature_settings_custom_mb_hint)
                .setView(container)
                .setNegativeButton(R.string.feature_settings_cancel, null)
                .setPositiveButton(R.string.feature_settings_confirm, (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    try {
                        long megabytes = Long.parseLong(value);
                        viewModel.setQuotaBytes(megabytes * 1024L * 1024L);
                    } catch (NumberFormatException e) {
                        Snackbar.make(binding.getRoot(), R.string.feature_settings_invalid_number,
                                Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    /** 选择保留的最近未听条数。 */
    private void showKeepUnplayedDialog() {
        CharSequence[] labels = {"1 条", "3 条", "5 条", "10 条"};
        int[] values = {1, 3, 5, 10};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.feature_settings_keep_unplayed, 3))
                .setItems(labels, (dialog, which) -> viewModel.setKeepUnplayedCount(values[which]))
                .setNegativeButton(R.string.feature_settings_cancel, null)
                .show();
    }

    /** 选择已播完剧集的保留天数。 */
    private void showDeleteAfterDaysDialog() {
        CharSequence[] labels = {"1 天", "7 天", "14 天", "30 天"};
        int[] values = {1, 7, 14, 30};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.feature_settings_delete_after_days, 7))
                .setItems(labels, (dialog, which) -> viewModel.setDeleteAfterDays(values[which]))
                .setNegativeButton(R.string.feature_settings_cancel, null)
                .show();
    }

    /** 字节数转可读文本。 */
    private String formatSize(long bytes) {
        if (bytes >= 1024L * 1024L * 1024L) {
            long gb = bytes / (1024L * 1024L * 1024L);
            long rest = (bytes % (1024L * 1024L * 1024L)) / (1024L * 1024L);
            return gb + "." + (rest / 100) + " GB";
        }
        if (bytes >= 1024L * 1024L) {
            long mb = bytes / (1024L * 1024L);
            return mb + " MB";
        }
        return bytes + " B";
    }
}
