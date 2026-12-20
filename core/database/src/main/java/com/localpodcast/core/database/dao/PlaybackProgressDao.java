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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(PlaybackProgressEntity progress);

    @Query("SELECT * FROM playback_progress WHERE episode_id = :episodeId")
    LiveData<PlaybackProgressEntity> observe(long episodeId);

    @Query("SELECT COUNT(*) FROM playback_progress WHERE completed = 1")
    LiveData<Integer> observeCompletedCount();
}
