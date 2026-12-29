package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/**
 * 听后笔记表：每期剧集独立一份，主键即剧集 id，随剧集级联删除。
 */
@Entity(tableName = "episode_notes",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE))
public class EpisodeNoteEntity {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "content")
    public String content;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
