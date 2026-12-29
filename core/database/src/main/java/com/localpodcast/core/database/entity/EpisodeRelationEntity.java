package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 笔记关联表：在两个不同剧集之间建立关联，任一端删除时级联清理。
 */
@Entity(tableName = "episode_relations",
        foreignKeys = {
                @ForeignKey(entity = EpisodeEntity.class,
                        parentColumns = "id",
                        childColumns = "from_episode_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = EpisodeEntity.class,
                        parentColumns = "id",
                        childColumns = "to_episode_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {@Index("from_episode_id"),
                @Index("to_episode_id"),
                @Index(value = {"from_episode_id", "to_episode_id"}, unique = true)})
public class EpisodeRelationEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "from_episode_id")
    public long fromEpisodeId;

    @ColumnInfo(name = "to_episode_id")
    public long toEpisodeId;

    @ColumnInfo(name = "note")
    public String note;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
