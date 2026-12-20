package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

import com.localpodcast.core.model.DownloadState;

/**
 * 下载任务表：随剧集级联删除。
 */
@Entity(tableName = "download_tasks",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE))
public class DownloadTaskEntity {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @NonNull
    @ColumnInfo(name = "state")
    public DownloadState state = DownloadState.QUEUED;

    @ColumnInfo(name = "bytes_downloaded")
    public long bytesDownloaded;

    @ColumnInfo(name = "total_bytes")
    public long totalBytes;

    @ColumnInfo(name = "etag")
    public String etag;

    @ColumnInfo(name = "last_modified")
    public String lastModified;

    @ColumnInfo(name = "local_path")
    public String localPath;

    @ColumnInfo(name = "attempt_count")
    public int attemptCount;

    @ColumnInfo(name = "error_message")
    public String errorMessage;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    @ColumnInfo(name = "last_accessed_at")
    public Long lastAccessedAt;
}
