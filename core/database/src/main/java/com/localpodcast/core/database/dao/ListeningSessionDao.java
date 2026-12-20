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
}
