package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 剧集转写文本表：以 JSON 保存带时间戳的字幕片段，随剧集级联删除。
 */
@Entity(tableName = "episode_transcripts",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("episode_id")})
public class EpisodeTranscriptEntity {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    /** 来源：REMOTE（podcast:transcript）/ LOCAL（用户导入）。 */
    @ColumnInfo(name = "source")
    public String source;

    /** {@code List<TranscriptSegment>} 的 JSON 序列化。 */
    @ColumnInfo(name = "segments_json")
    public String segmentsJson;

    @ColumnInfo(name = "segment_count")
    public int segmentCount;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
