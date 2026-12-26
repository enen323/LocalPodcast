package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.localpodcast.core.database.entity.QueueItemEntity;
import com.localpodcast.core.database.entity.QueueItemRow;

import java.util.List;

/**
 * 播放队列的读写接口。
 *
 * <p>队列按 {@code position} 升序排列；重排时整体重写位置，保证顺序稳定。
 */
@Dao
public interface QueueDao {

    @Query("SELECT * FROM queue_items ORDER BY position ASC, id ASC")
    LiveData<List<QueueItemEntity>> observeAll();

    @Query("SELECT * FROM queue_items ORDER BY position ASC, id ASC")
    List<QueueItemEntity> getAll();

    @Query("SELECT q.id AS id, q.episode_id AS episode_id, q.position AS position,"
            + " q.added_at AS added_at, e.title AS title, f.title AS feed_title,"
            + " e.duration_ms AS duration_ms"
            + " FROM queue_items q"
            + " INNER JOIN episodes e ON e.id = q.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " ORDER BY q.position ASC, q.id ASC")
    LiveData<List<QueueItemRow>> observeRows();

    @Query("SELECT q.id AS id, q.episode_id AS episode_id, q.position AS position,"
            + " q.added_at AS added_at, e.title AS title, f.title AS feed_title,"
            + " e.duration_ms AS duration_ms"
            + " FROM queue_items q"
            + " INNER JOIN episodes e ON e.id = q.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " ORDER BY q.position ASC, q.id ASC")
    List<QueueItemRow> getRows();

    @Query("SELECT * FROM queue_items WHERE episode_id = :episodeId LIMIT 1")
    QueueItemEntity findByEpisode(long episodeId);

    @Query("SELECT COUNT(*) FROM queue_items")
    int count();

    @Insert
    long insert(QueueItemEntity item);

    @Update
    void update(QueueItemEntity item);

    @Query("UPDATE queue_items SET position = :position WHERE id = :id")
    void updatePosition(long id, int position);

    @Query("DELETE FROM queue_items WHERE episode_id = :episodeId")
    int deleteByEpisode(long episodeId);

    @Query("DELETE FROM queue_items")
    void clear();
}
