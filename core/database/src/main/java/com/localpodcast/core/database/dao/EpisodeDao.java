package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.localpodcast.core.database.entity.DownloadCandidateRow;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.EpisodeListRow;
import com.localpodcast.core.database.entity.FeedLatestEpisode;
import com.localpodcast.core.database.entity.FeedUnreadCount;

import java.util.List;

/**
 * 剧集的读写接口。
 *
 * <p>列表查询按“订阅范围 / 分类 / 关键词 / 筛选口径”取交集，排序固定为
 * {@code published_at DESC, id DESC}，配合 {@code LIMIT/OFFSET} 实现稳定分页。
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
            + " OR feed_id IN (SELECT id FROM feeds"
            + "                 WHERE title LIKE :pattern ESCAPE '!'"
            + "                    OR author LIKE :pattern ESCAPE '!'"
            + "                    OR description LIKE :pattern ESCAPE '!')"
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

    // —— 列表查询（订阅范围 / 分类 / 关键词 / 筛选口径）——

    /**
     * 联表查询剧集列表行。
     *
     * @param feedId        订阅 id，0 表示全部订阅
     * @param category     分类名，null 表示全部分类
     * @param uncategorized “未分类”的分类名
     * @param keyword       关键词，null 表示不过滤
     * @param pattern       关键词的 LIKE 模式（已转义）
     * @param filter        筛选口径名称
     * @param limit         单页数量，-1 表示不限
     * @param offset        起始偏移
     */
    @Query("SELECT e.*,"
            + " p.position_ms AS progress_position_ms,"
            + " p.duration_ms AS progress_duration_ms,"
            + " p.completed AS progress_completed,"
            + " d.state AS download_state,"
            + " d.local_path AS download_local_path,"
            + " f.title AS feed_title"
            + " FROM episodes e"
            + " LEFT JOIN playback_progress p ON p.episode_id = e.id"
            + " LEFT JOIN download_tasks d ON d.episode_id = e.id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " WHERE e.in_feed = 1"
            + " AND (:feedId = 0 OR e.feed_id = :feedId)"
            + " AND (:category IS NULL"
            + "   OR (:category = :uncategorized"
            + "       AND e.feed_id NOT IN (SELECT feed_id FROM feed_categories))"
            + "   OR (:category <> :uncategorized"
            + "       AND e.feed_id IN (SELECT feed_id FROM feed_categories WHERE category = :category)))"
            + " AND (:keyword IS NULL"
            + "   OR e.title LIKE :pattern ESCAPE '!'"
            + "   OR e.description LIKE :pattern ESCAPE '!'"
            + "   OR e.feed_id IN (SELECT id FROM feeds"
            + "                   WHERE title LIKE :pattern ESCAPE '!'"
            + "                      OR author LIKE :pattern ESCAPE '!'"
            + "                      OR description LIKE :pattern ESCAPE '!'))"
            + " AND (:filter = 'ALL'"
            + "   OR (:filter = 'UNPLAYED' AND (p.completed IS NULL OR p.completed = 0))"
            + "   OR (:filter = 'DOWNLOADED' AND d.state = 'COMPLETED')"
            + "   OR (:filter = 'FAVORITE' AND e.favorite = 1))"
            + " ORDER BY e.published_at DESC, e.id DESC"
            + " LIMIT :limit OFFSET :offset")
    LiveData<List<EpisodeListRow>> observeList(long feedId, String category, String uncategorized,
                                                String keyword, String pattern, String filter,
                                                int limit, int offset);

    /**
     * 与 {@link #observeList} 相同条件的计数。
     */
    @Query("SELECT COUNT(*)"
            + " FROM episodes e"
            + " LEFT JOIN playback_progress p ON p.episode_id = e.id"
            + " LEFT JOIN download_tasks d ON d.episode_id = e.id"
            + " WHERE e.in_feed = 1"
            + " AND (:feedId = 0 OR e.feed_id = :feedId)"
            + " AND (:category IS NULL"
            + "   OR (:category = :uncategorized"
            + "       AND e.feed_id NOT IN (SELECT feed_id FROM feed_categories))"
            + "   OR (:category <> :uncategorized"
            + "       AND e.feed_id IN (SELECT feed_id FROM feed_categories WHERE category = :category)))"
            + " AND (:keyword IS NULL"
            + "   OR e.title LIKE :pattern ESCAPE '!'"
            + "   OR e.description LIKE :pattern ESCAPE '!'"
            + "   OR e.feed_id IN (SELECT id FROM feeds"
            + "                   WHERE title LIKE :pattern ESCAPE '!'"
            + "                      OR author LIKE :pattern ESCAPE '!'"
            + "                      OR description LIKE :pattern ESCAPE '!'))"
            + " AND (:filter = 'ALL'"
            + "   OR (:filter = 'UNPLAYED' AND (p.completed IS NULL OR p.completed = 0))"
            + "   OR (:filter = 'DOWNLOADED' AND d.state = 'COMPLETED')"
            + "   OR (:filter = 'FAVORITE' AND e.favorite = 1))")
    LiveData<Integer> observeCount(long feedId, String category, String uncategorized,
                                   String keyword, String pattern, String filter);

    // —— 订阅首页统计 ——

    /** 各订阅的未听剧集数量。 */
    @Query("SELECT e.feed_id AS feed_id, COUNT(*) AS unread_count FROM episodes e"
            + " WHERE e.in_feed = 1"
            + " AND NOT EXISTS (SELECT 1 FROM playback_progress p"
            + "                 WHERE p.episode_id = e.id AND p.completed = 1)"
            + " GROUP BY e.feed_id")
    LiveData<List<FeedUnreadCount>> observeUnreadCounts();

    /** 各订阅最近一集剧集的发布时间。 */
    @Query("SELECT e.feed_id AS feed_id, MAX(e.published_at) AS latest_published_at FROM episodes e"
            + " WHERE e.in_feed = 1 GROUP BY e.feed_id")
    LiveData<List<FeedLatestEpisode>> observeLatestPublishedAt();

    /** 订阅下的剧集 id（取消订阅时用于取消下载任务）。 */
    @Query("SELECT id FROM episodes WHERE feed_id = :feedId")
    List<Long> getIdsByFeed(long feedId);

    // —— 下载相关查询 ——

    /**
     * 可下载的剧集 id：订阅下未下载完成、音频、具备媒体地址的剧集。
     *
     * @param feedId 订阅 id，0 表示全部订阅
     */
    @Query("SELECT e.id FROM episodes e"
            + " WHERE e.in_feed = 1"
            + " AND (:feedId = 0 OR e.feed_id = :feedId)"
            + " AND e.media_kind = 'AUDIO'"
            + " AND e.enclosure_url IS NOT NULL AND e.enclosure_url != ''"
            + " AND NOT EXISTS (SELECT 1 FROM download_tasks d"
            + "                 WHERE d.episode_id = e.id AND d.state = 'COMPLETED')"
            + " ORDER BY e.published_at DESC, e.id DESC")
    List<Long> getDownloadableEpisodeIds(long feedId);

    /**
     * 自动下载候选剧集：开启自动下载之后新增、音频、尚未下载的剧集。
     *
     * @param feedId 订阅 id
     * @param since  开启自动下载的时间戳
     */
    @Query("SELECT e.id AS episode_id, e.feed_id AS feed_id, e.title AS title,"
            + " e.published_at AS published_at, e.added_at AS added_at,"
            + " e.media_kind AS media_kind, e.size_bytes AS size_bytes"
            + " FROM episodes e"
            + " WHERE e.feed_id = :feedId"
            + " AND e.in_feed = 1"
            + " AND e.added_at >= :since"
            + " AND e.media_kind = 'AUDIO'"
            + " AND e.enclosure_url IS NOT NULL AND e.enclosure_url != ''"
            + " AND NOT EXISTS (SELECT 1 FROM download_tasks d"
            + "                 WHERE d.episode_id = e.id"
            + "                   AND d.state IN ('QUEUED','DOWNLOADING','PAUSED','COMPLETED'))"
            + " ORDER BY e.published_at DESC, e.id DESC")
    List<DownloadCandidateRow> getAutoDownloadCandidates(long feedId, long since);

    /** 订阅下已下载文件的本地路径（取消订阅时用于清理文件）。 */
    @Query("SELECT d.local_path FROM download_tasks d"
            + " INNER JOIN episodes e ON e.id = d.episode_id"
            + " WHERE e.feed_id = :feedId AND d.local_path IS NOT NULL")
    List<String> getDownloadPathsByFeed(long feedId);
}
