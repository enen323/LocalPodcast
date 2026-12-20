package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 自动下载候选剧集行。
 */
public class DownloadCandidateRow {

    /** 剧集 id。 */
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    /** 所属订阅 id。 */
    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 剧集标题。 */
    @ColumnInfo(name = "title")
    public String title;

    /** 发布时间戳。 */
    @ColumnInfo(name = "published_at")
    public Long publishedAt;

    /** 首次入库时间戳。 */
    @ColumnInfo(name = "added_at")
    public Long addedAt;

    /** 媒体类型。 */
    @ColumnInfo(name = "media_kind")
    public String mediaKind;

    /** 媒体字节数。 */
    @ColumnInfo(name = "size_bytes")
    public Long sizeBytes;
}
