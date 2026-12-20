package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.localpodcast.core.database.entity.ListeningSessionEntity;

import java.util.List;

/**
 * 收听会话的读写接口。
 */
@Dao
public interface ListeningSessionDao {

    @Insert
    long insert(ListeningSessionEntity session);

    @Query("SELECT * FROM listening_sessions ORDER BY started_at DESC")
    LiveData<List<ListeningSessionEntity>> observeAll();

    @Query("SELECT * FROM listening_sessions WHERE episode_id = :episodeId ORDER BY started_at DESC")
    List<ListeningSessionEntity> getByEpisode(long episodeId);

    @Query("SELECT SUM(listened_ms) FROM listening_sessions")
    LiveData<Long> observeTotalListenedMs();

    /**
     * 更新进行中的会话：周期落库时写入累计时长与最大播放位置。
     *
     * <p>会话按"剧集 + 开始时间"定位，因此周期落库不会产生重复行。
     *
     * @return 更新的行数；没有匹配行时返回 0（此时应当插入新行）
     */
    @Query("UPDATE listening_sessions SET listened_ms = :listenedMs,"
            + " max_position_ms = :maxPositionMs, ended_at = :endedAt"
            + " WHERE episode_id = :episodeId AND started_at = :startedAt")
    int updateProgress(long episodeId, long startedAt, long listenedMs, long maxPositionMs,
                       Long endedAt);

    /**
     * 清空全部会话记录。
     *
     * <p>只移除展示用的播放历史，不影响按日聚合的累计统计与已听剧集数。
     */
    @Query("DELETE FROM listening_sessions")
    int deleteAll();
}
