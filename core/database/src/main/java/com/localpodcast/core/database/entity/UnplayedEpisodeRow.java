package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 未听列表查询结果。
 */
public class UnplayedEpisodeRow {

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

    @ColumnInfo(name = "position_ms")
    public long positionMs;
}
