package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 收听会话表：记录实际播放时段，用于统计与播放历史。
 *
 * <p>刻意不建立到剧集的外键：取消订阅后剧集被删除，但已累计的收听历史需要保留。
 */
@Entity(tableName = "listening_sessions", indices = {@Index("episode_id")})
public class ListeningSessionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "started_at")
    public long startedAt;

    @ColumnInfo(name = "ended_at")
    public Long endedAt;

    /** 实际收听时长（毫秒）。 */
    @ColumnInfo(name = "listened_ms")
    public long listenedMs;

    /** 会话到达过的最大播放位置（毫秒）。 */
    @ColumnInfo(name = "max_position_ms")
    public long maxPositionMs;
}
