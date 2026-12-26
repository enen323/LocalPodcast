package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Embedded;

/**
 * 自动清理候选行：下载任务 + 播放状态 + 收藏标记。
 */
public class DownloadCleanupRow {

    /** 下载任务本体。 */
    @Embedded
    public DownloadTaskEntity task;

    /** 剧集标题。 */
    @ColumnInfo(name = "episode_title")
    public String episodeTitle;

    /** 所属订阅 id。 */
    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 是否收藏。 */
    @ColumnInfo(name = "favorite")
    public boolean favorite;

    /** 发布时间戳。 */
    @ColumnInfo(name = "published_at")
    public Long publishedAt;

    /** 是否已听完（没有进度记录时为 null）。 */
    @ColumnInfo(name = "completed")
    public Boolean completed;

    /** 最后播放时间戳。 */
    @ColumnInfo(name = "last_played_at")
    public Long lastPlayedAt;
}
