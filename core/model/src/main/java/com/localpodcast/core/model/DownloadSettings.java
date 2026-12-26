package com.localpodcast.core.model;

/**
 * 下载相关设置的不可变快照。
 */
public final class DownloadSettings {

    /** 默认存储配额：1GB。 */
    public static final long DEFAULT_QUOTA_BYTES = 1024L * 1024L * 1024L;

    /** 默认保留的最近未听条数。 */
    public static final int DEFAULT_KEEP_UNPLAYED = 3;

    /** 默认已播完超期天数。 */
    public static final int DEFAULT_DELETE_AFTER_DAYS = 7;

    /** 最小配额：500MB。 */
    public static final long MIN_QUOTA_BYTES = 500L * 1024L * 1024L;

    private final long quotaBytes;
    private final boolean autoCleanupEnabled;
    private final int keepUnplayedCount;
    private final int deleteAfterDays;
    private final boolean autoDownloadWifiOnly;

    public DownloadSettings(long quotaBytes, boolean autoCleanupEnabled, int keepUnplayedCount,
                            int deleteAfterDays, boolean autoDownloadWifiOnly) {
        this.quotaBytes = quotaBytes;
        this.autoCleanupEnabled = autoCleanupEnabled;
        this.keepUnplayedCount = keepUnplayedCount;
        this.deleteAfterDays = deleteAfterDays;
        this.autoDownloadWifiOnly = autoDownloadWifiOnly;
    }

    /** 默认设置。 */
    public static DownloadSettings defaults() {
        return new DownloadSettings(DEFAULT_QUOTA_BYTES, false, DEFAULT_KEEP_UNPLAYED,
                DEFAULT_DELETE_AFTER_DAYS, true);
    }

    public long getQuotaBytes() {
        return quotaBytes;
    }

    public boolean isAutoCleanupEnabled() {
        return autoCleanupEnabled;
    }

    public int getKeepUnplayedCount() {
        return keepUnplayedCount;
    }

    public int getDeleteAfterDays() {
        return deleteAfterDays;
    }

    public boolean isAutoDownloadWifiOnly() {
        return autoDownloadWifiOnly;
    }

    /** 复制并替换配额。 */
    public DownloadSettings withQuotaBytes(long newQuota) {
        return new DownloadSettings(newQuota, autoCleanupEnabled, keepUnplayedCount,
                deleteAfterDays, autoDownloadWifiOnly);
    }
}
