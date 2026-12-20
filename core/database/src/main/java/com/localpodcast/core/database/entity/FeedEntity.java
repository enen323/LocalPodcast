package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 订阅表：{@code url} 规范化后唯一。
 */
@Entity(tableName = "feeds", indices = {@Index(value = {"url"}, unique = true)})
public class FeedEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    /** 规范化后的订阅地址。 */
    @NonNull
    @ColumnInfo(name = "url")
    public String url = "";

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "site_url")
    public String siteUrl;

    @ColumnInfo(name = "description")
    public String description;

    @ColumnInfo(name = "image_url")
    public String imageUrl;

    @ColumnInfo(name = "author")
    public String author;

    /** 条件请求使用的 ETag。 */
    @ColumnInfo(name = "etag")
    public String etag;

    /** 条件请求使用的 Last-Modified。 */
    @ColumnInfo(name = "last_modified")
    public String lastModified;

    @ColumnInfo(name = "last_fetched_at")
    public Long lastFetchedAt;

    @ColumnInfo(name = "last_success_at")
    public Long lastSuccessAt;

    /** 上次失败原因，成功后清空。 */
    @ColumnInfo(name = "last_error")
    public String lastError;

    @ColumnInfo(name = "sort_order")
    public int sortOrder;

    /** 是否参与后台定时刷新。 */
    @ColumnInfo(name = "keep_updated")
    public boolean keepUpdated = true;

    /** 是否开启自动下载新剧集。 */
    @ColumnInfo(name = "auto_download_enabled", defaultValue = "0")
    public boolean autoDownloadEnabled;

    /** 自动下载保留的最近未播条数。 */
    @ColumnInfo(name = "auto_download_limit", defaultValue = "3")
    public int autoDownloadLimit = 3;

    /** 已播完剧集的下载保留天数。 */
    @ColumnInfo(name = "auto_delete_after_days", defaultValue = "7")
    public int autoDeleteAfterDays = 7;

    /** 每订阅倍速覆盖（null 表示跟随全局）。 */
    @ColumnInfo(name = "playback_speed_override")
    public Float playbackSpeedOverride;

    /** 每订阅跳过片头时长（毫秒）。 */
    @ColumnInfo(name = "skip_intro_ms")
    public Long skipIntroMs;

    /** 每订阅跳过片尾时长（毫秒）。 */
    @ColumnInfo(name = "skip_outro_ms")
    public Long skipOutroMs;

    /** 每订阅跳过静音覆盖（null 表示跟随全局）。 */
    @ColumnInfo(name = "skip_silence_override")
    public Boolean skipSilenceOverride;

    /** 每订阅音量增强档位（dB）。 */
    @ColumnInfo(name = "volume_boost_override")
    public Integer volumeBoostOverride;

    @ColumnInfo(name = "subscribed_at")
    public long subscribedAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
