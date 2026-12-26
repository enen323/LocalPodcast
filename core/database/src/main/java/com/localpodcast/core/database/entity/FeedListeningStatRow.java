package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 订阅收听排行查询结果。
 */
public class FeedListeningStatRow {

    @ColumnInfo(name = "feed_id")
    public long feedId;

    @ColumnInfo(name = "feed_title")
    public String feedTitle;

    @ColumnInfo(name = "listened_ms")
    public long listenedMs;
}
