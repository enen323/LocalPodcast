package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 播放队列表：随剧集级联删除。
 */
@Entity(tableName = "queue_items",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("episode_id")})
public class QueueItemEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    /** 队列位置（升序）。 */
    @ColumnInfo(name = "position")
    public int position;

    @ColumnInfo(name = "added_at")
    public long addedAt;
}
