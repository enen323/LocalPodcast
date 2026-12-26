package com.localpodcast.core.model;

/**
 * 剧集（Episode）领域模型。
 *
 * <p>对应计划书第 5 节 {@code episodes} 表。{@code enclosureUrl} 为 null 表示没有可播放媒体，
 * 剧集仍可展示；{@code mediaKind} 描述主 enclosure 类型（{@code video/*} → {@link MediaKind#VIDEO}），
 * {@code alternateUrl} / {@code alternateMimeType} 承载 Podcasting 2.0 的备用媒体源。
 */
public class Episode {

    /** 主键，由 Room 分配。 */
    public long id;

    /** 所属订阅 id。 */
    public long feedId;

    /** 剧集稳定标识；原始 guid 缺失时由规范化下载地址与发布时间合成。 */
    public String guid;

    /** 标题。 */
    public String title;

    /** 剧集页面地址。 */
    public String link;

    /** 简介（纯文本）。 */
    public String description;

    /** 正文 HTML（shownotes 原文）。 */
    public String contentHtml;

    /** 音频/视频下载地址，为 null 表示不可播放。 */
    public String enclosureUrl;

    /** 媒体 MIME 类型。 */
    public String mimeType;

    /** 媒体字节数。 */
    public Long sizeBytes;

    /** 时长（毫秒）。 */
    public Long durationMs;

    /** 发布时间戳（毫秒，UTC）。 */
    public Long publishedAt;

    /** 封面图地址。 */
    public String imageUrl;

    /** Podcasting 2.0 章节地址。 */
    public String chaptersUrl;

    /** 字幕地址。 */
    public String transcriptUrl;

    /** 字幕类型（vtt / srt 等）。 */
    public String transcriptType;

    /** 主媒体类型，默认音频。 */
    public MediaKind mediaKind = MediaKind.AUDIO;

    /** 备用媒体地址（Podcasting 2.0 alternateEnclosure）。 */
    public String alternateUrl;

    /** 备用媒体 MIME 类型。 */
    public String alternateMimeType;

    /** 是否收藏。 */
    public boolean favorite;

    /** 是否仍在订阅源中；刷新后消失的剧集标记为 false 但保留数据。 */
    public boolean inFeed = true;

    /** 首次入库时间戳（毫秒）。 */
    public long addedAt;

    /** 最后更新时间戳（毫秒）。 */
    public long updatedAt;

    /** 是否具备可播放的媒体地址。 */
    public boolean isPlayable() {
        return enclosureUrl != null && !enclosureUrl.trim().isEmpty();
    }
}
