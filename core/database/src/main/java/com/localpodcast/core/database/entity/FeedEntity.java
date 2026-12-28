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

    /** 订阅标题。 */
    @ColumnInfo(name = "title")
    public String title;

    /** 站点主页地址。 */
    @ColumnInfo(name = "site_url")
    public String siteUrl;

    /** 订阅简介。 */
    @ColumnInfo(name = "description")
    public String description;

    /** 封面图地址。 */
    @ColumnInfo(name = "image_url")
    public String imageUrl;

    /** 作者。 */
    @ColumnInfo(name = "author")
    public String author;

    /** 条件请求使用的 ETag。 */
    @ColumnInfo(name = "etag")
    public String etag;

    /** 条件请求使用的 Last-Modified。 */
    @ColumnInfo(name = "last_modified")
    public String lastModified;

    /** 上次抓取时间。 */
    @ColumnInfo(name = "last_fetched_at")
    public Long lastFetchedAt;

    /** 上次成功时间。 */
    @ColumnInfo(name = "last_success_at")
    public Long lastSuccessAt;

    /** 上次失败原因，成功后清空。 */
    @ColumnInfo(name = "last_error")
    public String lastError;

    /** 列表排序值。 */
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

    /** 开启自动下载的时间戳：只有该时间之后新增的剧集才会被自动下载。 */
    @ColumnInfo(name = "auto_download_enabled_at")
    public Long autoDownloadEnabledAt;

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

    /** 订阅时间。 */
    @ColumnInfo(name = "subscribed_at")
    public long subscribedAt;

    /** 最后更新时间。 */
    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    /** 是否接收该订阅的新剧集更新通知（默认关闭）。 */
    @ColumnInfo(name = "notify_enabled", defaultValue = "0")
    public boolean notifyEnabled;

    /** 连续刷新失败次数；成功清零。 */
    @ColumnInfo(name = "consecutive_failures", defaultValue = "0")
    public int consecutiveFailures;

    /** 上次失败的错误类型（ErrorType 名称）。 */
    @ColumnInfo(name = "last_error_type")
    public String lastErrorType;

    /** 上次健康检查时间。 */
    @ColumnInfo(name = "last_health_check_at")
    public Long lastHealthCheckAt;
}
