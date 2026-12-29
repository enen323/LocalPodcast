package com.localpodcast.feature.settings;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadSettings;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.PlaybackSceneController;
import com.localpodcast.core.model.repository.SubscriptionNotificationSettingsRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 设置页 ViewModel：下载配额、自动清理策略与"仅 Wi-Fi"开关。
 *
 * <p>设置写入后立即生效；调整配额会触发占用空间的淘汰。
 */
@HiltViewModel
public class SettingsViewModel extends ViewModel {

    /** 配额预设：500MB / 1GB / 2GB / 5GB。 */
    public static final long[] QUOTA_PRESETS = {
            500L * 1024L * 1024L,
            1L * 1024L * 1024L * 1024L,
            2L * 1024L * 1024L * 1024L,
            5L * 1024L * 1024L * 1024L
    };

    private final DownloadSettingsRepository settingsRepository;
    private final SubscriptionNotificationSettingsRepository notificationSettings;
    private final DiscoverSettingsRepository discoverSettings;
    private final DownloadService downloadService;
    private final TaskRunner taskRunner;
    private final Clock clock;
    private final PlaybackSceneController playbackController;

    private final MutableLiveData<SettingsUiState> state = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Long> refreshedAt = new MutableLiveData<>();

    @Inject
    public SettingsViewModel(DownloadSettingsRepository settingsRepository,
                              SubscriptionNotificationSettingsRepository notificationSettings,
                              DiscoverSettingsRepository discoverSettings,
                              DownloadService downloadService, TaskRunner taskRunner, Clock clock,
                              PlaybackSceneController playbackController) {
        this.settingsRepository = settingsRepository;
        this.notificationSettings = notificationSettings;
        this.discoverSettings = discoverSettings;
        this.downloadService = downloadService;
        this.taskRunner = taskRunner;
        this.clock = clock;
        this.playbackController = playbackController;
        this.refreshedAt.setValue(clock.nowMillis());
        reload();
    }

    /** 界面状态。 */
    public LiveData<SettingsUiState> getState() {
        return state;
    }

    /** 一次性提示消息。 */
    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<Long> getRefreshedAt() {
        return refreshedAt;
    }

    /** 重新读取设置。 */
    public void reload() {
        taskRunner.execute(() -> {
            state.postValue(new SettingsUiState(
                    settingsRepository.getDownloadQuotaBytes(),
                    settingsRepository.isAutoCleanupEnabled(),
                    settingsRepository.getAutoCleanupKeepUnplayed(),
                    settingsRepository.getAutoCleanupDeleteAfterDays(),
                    settingsRepository.isAutoDownloadWifiOnly(),
                    notificationSettings.isSubscriptionNotificationsEnabled(),
                    discoverSettings.isDiscoverEnabled(),
                    discoverSettings.getDirectoryBaseUrl()));
        });
    }

    /** 调整下载配额；调低后立即触发淘汰。 */
    public void setQuotaBytes(long quotaBytes) {
        taskRunner.execute(() -> {
            downloadService.setQuotaBytes(quotaBytes);
            messages.postValue(new Event<>("下载配额已更新"));
            reload();
        });
    }

    /** 开关自动清理。 */
    public void setAutoCleanupEnabled(boolean enabled) {
        taskRunner.execute(() -> {
            settingsRepository.setAutoCleanupEnabled(enabled);
            messages.postValue(new Event<>(enabled ? "已开启自动清理" : "已关闭自动清理"));
            reload();
        });
    }

    /** 设置每订阅保留的最近未听条数。 */
    public void setKeepUnplayedCount(int count) {
        taskRunner.execute(() -> {
            settingsRepository.setAutoCleanupKeepUnplayed(Math.max(0, count));
            reload();
        });
    }

    /** 设置已播完剧集的保留天数。 */
    public void setDeleteAfterDays(int days) {
        taskRunner.execute(() -> {
            settingsRepository.setAutoCleanupDeleteAfterDays(Math.max(0, days));
            reload();
        });
    }

    /** 设置自动下载是否仅在 Wi-Fi 下执行。 */
    public void setAutoDownloadWifiOnly(boolean wifiOnly) {
        taskRunner.execute(() -> {
            settingsRepository.setAutoDownloadWifiOnly(wifiOnly);
            reload();
        });
    }

    /** 设置是否开启订阅更新通知（全局）。 */
    public void setSubscriptionNotificationsEnabled(boolean enabled) {
        taskRunner.execute(() -> {
            notificationSettings.setSubscriptionNotificationsEnabled(enabled);
            reload();
        });
    }

    /** 设置是否开启播客发现入口。 */
    public void setDiscoverEnabled(boolean enabled) {
        taskRunner.execute(() -> {
            discoverSettings.setDiscoverEnabled(enabled);
            messages.postValue(new Event<>(enabled ? "已开启播客发现" : "已关闭播客发现"));
            reload();
        });
    }

    /** 设置播客目录源地址；仅接受 http/https 地址。 */
    public void setDirectoryBaseUrl(String baseUrl) {
        String trimmed = baseUrl == null ? "" : baseUrl.trim();
        String lower = trimmed.toLowerCase(java.util.Locale.ROOT);
        if (!(lower.startsWith("http://") || lower.startsWith("https://")) || trimmed.length() <= 8) {
            messages.postValue(new Event<>("目录源地址需以 http/https 开头"));
            return;
        }
        taskRunner.execute(() -> {
            discoverSettings.setDirectoryBaseUrl(trimmed);
            messages.postValue(new Event<>("目录源地址已更新"));
            reload();
        });
    }

    /** 当前播放场景。 */
    public LiveData<PlaybackScene> getPlaybackScene() {
        return playbackController.getPlaybackScene();
    }

    /** 切换播放场景；立即作用于当前播放并持久化。 */
    public void setPlaybackScene(PlaybackScene scene) {
        playbackController.setPlaybackScene(scene);
        messages.postValue(new Event<>("播放场景已更新"));
    }

    /** 默认配额。 */
    public static long defaultQuotaBytes() {
        return DownloadSettings.DEFAULT_QUOTA_BYTES;
    }
}
