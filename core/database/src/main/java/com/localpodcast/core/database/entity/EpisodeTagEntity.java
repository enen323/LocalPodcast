package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * 剧集（收藏）-标签关联表：剧集或标签删除时级联清理。
 */
@Entity(tableName = "episode_tags",
        primaryKeys = {"episode_id", "tag_id"},
        foreignKeys = {
                @ForeignKey(entity = EpisodeEntity.class,
                        parentColumns = "id",
                        childColumns = "episode_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = TagEntity.class,
                        parentColumns = "id",
                        childColumns = "tag_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {@Index("episode_id"), @Index("tag_id")})
public class EpisodeTagEntity {

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "tag_id")
    public long tagId;
}
