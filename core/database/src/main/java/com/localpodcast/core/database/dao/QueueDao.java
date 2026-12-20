package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.localpodcast.core.database.entity.QueueItemEntity;

import java.util.List;

/**
 * 播放队列的读写接口。
 */
@Dao
public interface QueueDao {

    @Query("SELECT * FROM queue_items ORDER BY position ASC, id ASC")
    LiveData<List<QueueItemEntity>> observeAll();

    @Query("SELECT * FROM queue_items ORDER BY position ASC, id ASC")
    List<QueueItemEntity> getAll();

    @Query("SELECT * FROM queue_items WHERE episode_id = :episodeId LIMIT 1")
    QueueItemEntity findByEpisode(long episodeId);

    @Insert
    long insert(QueueItemEntity item);

    @Query("DELETE FROM queue_items WHERE episode_id = :episodeId")
    int deleteByEpisode(long episodeId);

    @Query("DELETE FROM queue_items")
    void clear();
}
