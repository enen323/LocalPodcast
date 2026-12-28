package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 新节目收件箱条目：与播放进度/收藏独立，随剧集级联删除。
 *
 * <p>{@code archived_at = NULL} 表示未读（仍在收件箱），非 NULL 表示已读归档时间。
 */
@Entity(tableName = "inbox_entries",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("archived_at")})
public class InboxEntryEntity {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "archived_at")
    public Long archivedAt;

    /** 入库时间，等于 {@code episodes.added_at}。 */
    @ColumnInfo(name = "received_at")
    public long receivedAt;
}
