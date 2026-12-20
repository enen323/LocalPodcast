package com.localpodcast.core.model.repository;

/**
 * 下载相关设置的读写接口（DataStore 持久化）。
 */
public interface DownloadSettingsRepository {

    /** 读取下载配额（字节）。 */
    long getDownloadQuotaBytes();

    /** 写入下载配额（字节）。 */
    void setDownloadQuotaBytes(long bytes);

    /** 是否开启自动清理。 */
    boolean isAutoCleanupEnabled();

    /** 开关自动清理。 */
    void setAutoCleanupEnabled(boolean enabled);

    /** 每订阅保留的最近未听条数。 */
    int getAutoCleanupKeepUnplayed();

    /** 设置每订阅保留的最近未听条数。 */
    void setAutoCleanupKeepUnplayed(int count);

    /** 已播完剧集的下载保留天数。 */
    int getAutoCleanupDeleteAfterDays();

    /** 设置已播完剧集的下载保留天数。 */
    void setAutoCleanupDeleteAfterDays(int days);

    /** 自动下载是否仅在 Wi-Fi 下执行。 */
    boolean isAutoDownloadWifiOnly();

    /** 设置自动下载是否仅在 Wi-Fi 下执行。 */
    void setAutoDownloadWifiOnly(boolean wifiOnly);
}
