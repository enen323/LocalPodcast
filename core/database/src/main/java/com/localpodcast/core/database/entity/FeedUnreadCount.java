package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 订阅的未听剧集数量。
 */
public class FeedUnreadCount {

    /** 订阅 id。 */
    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 未听剧集数量。 */
    @ColumnInfo(name = "unread_count")
    public int unreadCount;
}
