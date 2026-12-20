package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 播放历史查询结果：同一剧集的多次会话合并为一条。
 */
public class PlaybackHistoryRow {

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "feed_id")
    public long feedId;

    @ColumnInfo(name = "feed_title")
    public String feedTitle;

    @ColumnInfo(name = "published_at")
    public Long publishedAt;

    @ColumnInfo(name = "duration_ms")
    public Long durationMs;

    @ColumnInfo(name = "image_url")
    public String imageUrl;

    @ColumnInfo(name = "last_listened_at")
    public long lastListenedAt;

    @ColumnInfo(name = "session_count")
    public int sessionCount;

    @ColumnInfo(name = "total_listened_ms")
    public long totalListenedMs;

    @ColumnInfo(name = "last_position_ms")
    public long lastPositionMs;
}
