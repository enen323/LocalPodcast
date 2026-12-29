package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 时间点书签表：保存剧集播放位置与备注，随剧集级联删除。
 */
@Entity(tableName = "bookmarks",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index(value = {"episode_id", "position_ms"})})
public class BookmarkEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "position_ms")
    public long positionMs;

    public String note;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
