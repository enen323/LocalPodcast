package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 队列联表查询结果：队列项 + 剧集摘要。
 *
 * <p>队列页需要展示标题、订阅名与时长，这些字段来自 {@code episodes} 与 {@code feeds}。
 */
public class QueueItemRow {

    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "position")
    public int position;

    @ColumnInfo(name = "added_at")
    public long addedAt;

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "feed_title")
    public String feedTitle;

    @ColumnInfo(name = "duration_ms")
    public Long durationMs;
}
