package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 收件箱未读剧集与订阅的对应关系（用于通知聚合）。
 */
public class InboxFeedEpisode {

    @ColumnInfo(name = "feed_id")
    public long feedId;

    @ColumnInfo(name = "episode_id")
    public long episodeId;
}
