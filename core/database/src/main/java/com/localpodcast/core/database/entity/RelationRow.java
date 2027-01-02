package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 关联列表查询投影：附带当前剧集视角下另一端的剧集标题。
 */
public class RelationRow {

    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "related_episode_id")
    public long relatedEpisodeId;

    @ColumnInfo(name = "related_title")
    public String relatedTitle;

    @ColumnInfo(name = "note")
    public String note;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
