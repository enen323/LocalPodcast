package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * 笔记-标签关联表：笔记删除或标签删除时级联清理。
 */
@Entity(tableName = "note_tags",
        primaryKeys = {"episode_id", "tag_id"},
        foreignKeys = {
                @ForeignKey(entity = EpisodeNoteEntity.class,
                        parentColumns = "episode_id",
                        childColumns = "episode_id",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = TagEntity.class,
                        parentColumns = "id",
                        childColumns = "tag_id",
                        onDelete = ForeignKey.CASCADE)
        },
        indices = {@Index("episode_id"), @Index("tag_id")})
public class NoteTagEntity {

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "tag_id")
    public long tagId;
}
