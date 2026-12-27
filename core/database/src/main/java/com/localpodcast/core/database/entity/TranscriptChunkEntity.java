package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 转写分块索引表：本地 RAG 检索与自动章节切分的最小单位，随剧集级联删除。
 */
@Entity(tableName = "transcript_chunks",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("episode_id"), @Index("feed_id")})
public class TranscriptChunkEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "feed_id")
    public long feedId;

    @ColumnInfo(name = "start_ms")
    public long startMs;

    @ColumnInfo(name = "end_ms")
    public long endMs;

    @ColumnInfo(name = "text")
    public String text;
}
