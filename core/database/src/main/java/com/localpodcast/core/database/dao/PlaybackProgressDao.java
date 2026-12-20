package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.PlaybackProgressEntity;

/**
 * 播放进度的读写接口。
 */
@Dao
public interface PlaybackProgressDao {

    @Query("SELECT * FROM playback_progress WHERE episode_id = :episodeId")
    PlaybackProgressEntity findByEpisode(long episodeId);

    @Query("SELECT * FROM playback_progress WHERE last_played_at > 0"
            + " ORDER BY last_played_at DESC, episode_id ASC LIMIT 1")
    PlaybackProgressEntity findMostRecentlyPlayed();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(PlaybackProgressEntity progress);

    @Query("SELECT * FROM playback_progress WHERE episode_id = :episodeId")
    LiveData<PlaybackProgressEntity> observe(long episodeId);

    @Query("SELECT COUNT(*) FROM playback_progress WHERE completed = 1")
    LiveData<Integer> observeCompletedCount();

    /** 已完成（已听）剧集数，阻塞读。 */
    @Query("SELECT COUNT(*) FROM playback_progress WHERE completed = 1")
    int getCompletedCount();

    @Query("UPDATE playback_progress SET position_ms = :positionMs, duration_ms = :durationMs,"
            + " completed = :completed, last_played_at = :timestamp, updated_at = :timestamp"
            + " WHERE episode_id = :episodeId")
    int updateState(long episodeId, long positionMs, long durationMs, boolean completed, long timestamp);

    @Query("DELETE FROM playback_progress WHERE episode_id = :episodeId")
    int deleteByEpisode(long episodeId);
}
