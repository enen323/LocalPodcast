package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.localpodcast.core.database.entity.CategoryCount;
import com.localpodcast.core.database.entity.FeedCategoryEntity;
import com.localpodcast.core.database.entity.FeedEntity;

import java.util.List;

/**
 * 订阅与分类的读写接口。
 */
@Dao
public interface FeedDao {

    @Query("SELECT * FROM feeds ORDER BY sort_order ASC, id ASC")
    LiveData<List<FeedEntity>> observeAll();

    @Query("SELECT * FROM feeds ORDER BY sort_order ASC, id ASC")
    List<FeedEntity> getAll();

    @Query("SELECT * FROM feeds WHERE id = :feedId")
    FeedEntity findById(long feedId);

    @Query("SELECT * FROM feeds WHERE url = :url LIMIT 1")
    FeedEntity findByUrl(String url);

    @Query("SELECT * FROM feeds WHERE keep_updated = 1 ORDER BY id ASC")
    List<FeedEntity> getKeepUpdated();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(FeedEntity feed);

    @Update
    void update(FeedEntity feed);

    @Query("UPDATE feeds SET title = :title, site_url = :siteUrl, description = :description,"
            + " image_url = :imageUrl, author = :author, etag = :etag, last_modified = :lastModified,"
            + " last_fetched_at = :timestamp, last_success_at = :timestamp, last_error = NULL,"
            + " updated_at = :timestamp WHERE id = :feedId")
    void updateMetadata(long feedId, String title, String siteUrl, String description, String imageUrl,
                        String author, String etag, String lastModified, long timestamp);

    @Query("UPDATE feeds SET last_success_at = :timestamp, last_fetched_at = :timestamp,"
            + " last_error = NULL, updated_at = :timestamp WHERE id = :feedId")
    void markSuccess(long feedId, long timestamp);

    @Query("UPDATE feeds SET last_error = :error, last_fetched_at = :timestamp,"
            + " updated_at = :timestamp WHERE id = :feedId")
    void markFailure(long feedId, String error, long timestamp);

    @Query("UPDATE feeds SET keep_updated = :keep_updated, updated_at = :timestamp WHERE id = :feedId")
    void updateKeepUpdated(long feedId, boolean keep_updated, long timestamp);

    /** 更新每订阅播放偏好覆盖（null 表示跟随全局设置）。 */
    @Query("UPDATE feeds SET playback_speed_override = :speed, skip_intro_ms = :skipIntro,"
            + " skip_outro_ms = :skipOutro, skip_silence_override = :skipSilence,"
            + " volume_boost_override = :volumeBoost, updated_at = :timestamp WHERE id = :feedId")
    void updatePlaybackPreferences(long feedId, Float speed, Long skipIntro, Long skipOutro,
                                   Boolean skipSilence, Integer volumeBoost, long timestamp);

    /**
     * 更新每订阅自动下载设置。
     *
     * @param enabledAt 开启自动下载的时间戳；关闭时传 null
     */
    @Query("UPDATE feeds SET auto_download_enabled = :enabled, auto_download_limit = :limit,"
            + " auto_download_enabled_at = :enabledAt, updated_at = :timestamp WHERE id = :feedId")
    void updateAutoDownload(long feedId, boolean enabled, int limit, Long enabledAt, long timestamp);

    /** 只更新自动下载保留条数。 */
    @Query("UPDATE feeds SET auto_download_limit = :limit, updated_at = :timestamp WHERE id = :feedId")
    void updateAutoDownloadLimit(long feedId, int limit, long timestamp);

    /** 开启了自动下载的订阅。 */
    @Query("SELECT * FROM feeds WHERE auto_download_enabled = 1 ORDER BY id ASC")
    List<FeedEntity> getAutoDownloadEnabled();

    @Query("DELETE FROM feeds WHERE id = :feedId")
    int deleteById(long feedId);

    // —— 分类 ——

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertCategory(FeedCategoryEntity category);

    @Query("DELETE FROM feed_categories WHERE feed_id = :feedId")
    void deleteCategories(long feedId);

    @Query("SELECT * FROM feed_categories ORDER BY feed_id ASC, category ASC")
    LiveData<List<FeedCategoryEntity>> observeAllCategories();

    @Query("SELECT category FROM feed_categories WHERE feed_id = :feedId ORDER BY category ASC")
    List<String> getCategories(long feedId);

    @Query("SELECT c.category AS category, COUNT(DISTINCT c.feed_id) AS feedCount"
            + " FROM feed_categories c GROUP BY c.category ORDER BY c.category ASC")
    LiveData<List<CategoryCount>> observeCategoryCounts();

    @Query("SELECT COUNT(*) FROM feeds WHERE id NOT IN (SELECT feed_id FROM feed_categories)")
    LiveData<Integer> observeUncategorizedCount();

    @Query("SELECT f.* FROM feeds f JOIN feed_categories c ON c.feed_id = f.id"
            + " WHERE c.category = :category ORDER BY f.sort_order ASC, f.id ASC")
    LiveData<List<FeedEntity>> observeByCategory(String category);

    @Query("SELECT * FROM feeds WHERE id NOT IN (SELECT feed_id FROM feed_categories)"
            + " ORDER BY sort_order ASC, id ASC")
    LiveData<List<FeedEntity>> observeUncategorized();
}
