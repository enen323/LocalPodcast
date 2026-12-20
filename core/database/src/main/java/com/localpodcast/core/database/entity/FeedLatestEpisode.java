package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 订阅最近一集剧集的发布时间。
 */
public class FeedLatestEpisode {

    /** 订阅 id。 */
    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 最近剧集发布时间（毫秒）。 */
    @ColumnInfo(name = "latest_published_at")
    public Long latestPublishedAt;
}
