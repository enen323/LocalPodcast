package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.localpodcast.core.database.entity.EpisodeEntity;

import java.util.List;

/**
 * 剧集的读写接口。
 */
@Dao
public interface EpisodeDao {

    @Query("SELECT * FROM episodes WHERE feed_id = :feedId AND in_feed = 1"
            + " ORDER BY published_at DESC, id DESC LIMIT :limit OFFSET :offset")
    LiveData<List<EpisodeEntity>> observeByFeed(long feedId, int limit, int offset);

    @Query("SELECT * FROM episodes WHERE in_feed = 1"
            + " ORDER BY published_at DESC, id DESC LIMIT :limit OFFSET :offset")
    LiveData<List<EpisodeEntity>> observeAll(int limit, int offset);

    @Query("SELECT * FROM episodes WHERE favorite = 1 ORDER BY published_at DESC, id DESC")
    LiveData<List<EpisodeEntity>> observeFavorites();

    @Query("SELECT * FROM episodes WHERE title LIKE :pattern ESCAPE '!'"
            + " OR description LIKE :pattern ESCAPE '!'"
            + " OR feed_id IN (SELECT id FROM feeds WHERE title LIKE :pattern ESCAPE '!')"
            + " ORDER BY published_at DESC, id DESC LIMIT :limit OFFSET :offset")
    LiveData<List<EpisodeEntity>> search(String pattern, int limit, int offset);

    @Query("SELECT * FROM episodes WHERE id = :episodeId")
    EpisodeEntity findById(long episodeId);

    @Query("SELECT * FROM episodes WHERE feed_id = :feedId AND guid = :guid LIMIT 1")
    EpisodeEntity findByGuid(long feedId, String guid);

    @Query("SELECT * FROM episodes WHERE feed_id = :feedId AND in_feed = 1 ORDER BY id ASC")
    List<EpisodeEntity> getByFeed(long feedId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(EpisodeEntity episode);

    @Update
    void update(EpisodeEntity episode);

    @Query("UPDATE episodes SET favorite = :favorite, updated_at = :timestamp WHERE id = :episodeId")
    void updateFavorite(long episodeId, boolean favorite, long timestamp);

    /** 本次响应中消失的剧集标记为不在订阅源中（数据保留）。 */
    @Query("UPDATE episodes SET in_feed = 0, updated_at = :timestamp"
            + " WHERE feed_id = :feedId AND in_feed = 1 AND guid NOT IN (:guids)")
    int markMissing(long feedId, List<String> guids, long timestamp);

    @Query("SELECT COUNT(*) FROM episodes WHERE feed_id = :feedId AND in_feed = 1")
    LiveData<Integer> observeCountByFeed(long feedId);
}
