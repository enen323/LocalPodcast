package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.localpodcast.core.database.entity.FeedSourceEntity;

import java.util.List;

/**
 * 订阅多源管理的读写接口。
 */
@Dao
public interface FeedSourceDao {

    @Query("SELECT * FROM feed_sources WHERE feed_id = :feedId ORDER BY priority ASC, id ASC")
    LiveData<List<FeedSourceEntity>> observeByFeed(long feedId);

    @Query("SELECT * FROM feed_sources WHERE feed_id = :feedId ORDER BY priority ASC, id ASC")
    List<FeedSourceEntity> getByFeed(long feedId);

    @Query("SELECT * FROM feed_sources WHERE url = :url LIMIT 1")
    FeedSourceEntity findByUrl(String url);

    @Query("SELECT * FROM feed_sources WHERE id = :id AND feed_id = :feedId")
    FeedSourceEntity findById(long feedId, long id);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(FeedSourceEntity source);

    @Update
    void update(FeedSourceEntity source);

    @Query("DELETE FROM feed_sources WHERE id = :id AND feed_id = :feedId")
    int delete(long feedId, long id);

    @Query("UPDATE feed_sources SET priority = :priority WHERE id = :id")
    void updatePriority(long id, int priority);

    @Query("UPDATE feed_sources SET status = :status, last_error = :lastError,"
            + " last_success_at = :lastSuccessAt, etag = :etag, last_modified = :lastModified"
            + " WHERE id = :id")
    void updateState(long id, String status, String lastError, Long lastSuccessAt,
                     String etag, String lastModified);

    @Query("UPDATE feed_sources SET status = :status WHERE feed_id = :feedId AND id <> :activeId"
            + " AND status <> 'BROKEN'")
    void markOthersStatus(long feedId, long activeId, String status);
}
