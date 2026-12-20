package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/**
 * 播放进度表：随剧集级联删除。
 */
@Entity(tableName = "playback_progress",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE))
public class PlaybackProgressEntity {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "position_ms")
    public long positionMs;

    @ColumnInfo(name = "duration_ms")
    public long durationMs;

    @ColumnInfo(name = "completed")
    public boolean completed;

    @ColumnInfo(name = "last_played_at")
    public Long lastPlayedAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
