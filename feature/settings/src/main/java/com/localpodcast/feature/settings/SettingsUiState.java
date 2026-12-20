package com.localpodcast.feature.settings;

/**
 * 设置页界面状态：下载相关的可调项。
 */
public final class SettingsUiState {

    private final long quotaBytes;
    private final boolean autoCleanupEnabled;
    private final int keepUnplayedCount;
    private final int deleteAfterDays;
    private final boolean autoDownloadWifiOnly;

    public SettingsUiState(long quotaBytes, boolean autoCleanupEnabled, int keepUnplayedCount,
                           int deleteAfterDays, boolean autoDownloadWifiOnly) {
        this.quotaBytes = quotaBytes;
        this.autoCleanupEnabled = autoCleanupEnabled;
        this.keepUnplayedCount = keepUnplayedCount;
        this.deleteAfterDays = deleteAfterDays;
        this.autoDownloadWifiOnly = autoDownloadWifiOnly;
    }

    /** 下载配额（字节）。 */
    public long getQuotaBytes() {
        return quotaBytes;
    }

    /** 是否开启自动清理。 */
    public boolean isAutoCleanupEnabled() {
        return autoCleanupEnabled;
    }

    /** 每订阅保留的最近未听条数。 */
    public int getKeepUnplayedCount() {
        return keepUnplayedCount;
    }

    /** 已播完剧集的保留天数。 */
    public int getDeleteAfterDays() {
        return deleteAfterDays;
    }

    /** 自动下载是否仅在 Wi-Fi 下执行。 */
    public boolean isAutoDownloadWifiOnly() {
        return autoDownloadWifiOnly;
    }
}
