package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 订阅（Feed）领域模型。
 *
 * <p>字段与计划书第 5 节 {@code feeds} 表一一对应：{@code keepUpdated} 控制是否参与后台定时刷新，
 * {@code autoDownload*} / {@code autoDeleteAfterDays} / {@code playback*} / {@code skip*} / {@code volumeBoost*}
 * 为每订阅偏好（可空表示“跟随全局设置”）。
 */
public class Feed {

    /** 主键，由 Room 分配。 */
    public long id;

    /** 规范化后的订阅地址，全局唯一。 */
    public String url;

    /** 订阅标题。 */
    public String title;

    /** 站点主页地址。 */
    public String siteUrl;

    /** 订阅简介。 */
    public String description;

    /** 封面图地址。 */
    public String imageUrl;

    /** 作者。 */
    public String author;

    /** 上次响应返回的 ETag，用于条件请求。 */
    public String etag;

    /** 上次响应返回的 Last-Modified，用于条件请求。 */
    public String lastModified;

    /** 上次发起请求的时间戳（毫秒）。 */
    public Long lastFetchedAt;

    /** 上次成功刷新的时间戳（毫秒）。 */
    public Long lastSuccessAt;

    /** 上次失败的错误信息，成功后清空。 */
    public String lastError;

    /** 手动排序序号。 */
    public int sortOrder;

    /** 是否参与后台定时刷新，默认开启。 */
    public boolean keepUpdated = true;

    /** 是否开启自动下载新剧集，默认关闭。 */
    public boolean autoDownloadEnabled;

    /** 自动下载保留的最近未播条数。 */
    public int autoDownloadLimit = 3;

    /** 开启自动下载的时间戳：只有该时间之后新增的剧集才会被自动下载。 */
    public Long autoDownloadEnabledAt;

    /** 已播完剧集的下载保留天数，0 表示不按天数清理。 */
    public int autoDeleteAfterDays = 7;

    /** 每订阅倍速覆盖，null 表示跟随全局设置。 */
    public Float playbackSpeedOverride;

    /** 每订阅跳过片头时长（毫秒），null 表示跟随全局设置。 */
    public Long skipIntroMs;

    /** 每订阅跳过片尾时长（毫秒），null 表示跟随全局设置。 */
    public Long skipOutroMs;

    /** 每订阅跳过静音覆盖，null 表示跟随全局设置。 */
    public Boolean skipSilenceOverride;

    /** 每订阅音量增强档位（dB），null 表示跟随全局设置。 */
    public Integer volumeBoostOverride;

    /** 订阅时间戳（毫秒）。 */
    public long subscribedAt;

    /** 最后更新时间戳（毫秒）。 */
    public long updatedAt;

    /** 是否接收该订阅的新节目更新通知。 */
    public boolean notifyEnabled;

    /** 连续刷新失败次数；成功清零。 */
    public int consecutiveFailures;

    /** 上次失败的错误类型（{@link FeedHealth.ErrorCategory} 名称）。 */
    public String lastErrorType;

    /** 上次健康检查时间（毫秒）。 */
    public Long lastHealthCheckAt;

    /** 分类（{@code itunes:category} / Atom {@code category}），去重且去空白。 */
    public final List<String> categories = new ArrayList<>();

    /** 是否属于“未分类”（没有任何分类）。 */
    public boolean isUncategorized() {
        return categories.isEmpty();
    }
}
