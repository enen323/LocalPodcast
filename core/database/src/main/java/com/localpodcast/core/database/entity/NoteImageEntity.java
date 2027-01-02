package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 笔记图片附件表：仅保存本地文件路径与元数据，随笔记/剧集级联删除。
 */
@Entity(tableName = "note_images",
        foreignKeys = @ForeignKey(entity = EpisodeNoteEntity.class,
                parentColumns = "episode_id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("episode_id")})
public class NoteImageEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "local_path")
    public String localPath;

    @ColumnInfo(name = "mime_type")
    public String mimeType;

    @ColumnInfo(name = "size_bytes")
    public long sizeBytes;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
