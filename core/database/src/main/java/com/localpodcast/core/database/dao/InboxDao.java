package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.InboxEntryEntity;
import com.localpodcast.core.database.entity.InboxFeedEpisode;
import com.localpodcast.core.database.entity.InboxRow;

import java.util.List;

/**
 * 新节目收件箱的读写接口。
 */
@Dao
public interface InboxDao {

    /**
     * 收件箱列表：按发布时间倒序，支持按订阅与分类筛选、分页。
     *
     * @param feedId        0 表示全部订阅
     * @param category      null 表示全部分类
     * @param uncategorized “未分类”的分类名
     * @param limit         单页数量，-1 表示不限
     * @param offset        起始偏移
     */
    @Query("SELECT i.archived_at, i.received_at, e.*,"
            + " f.title AS feed_title, f.image_url AS feed_image_url,"
            + " p.completed AS progress_completed, d.state AS download_state"
            + " FROM inbox_entries i"
            + " JOIN episodes e ON e.id = i.episode_id"
            + " JOIN feeds f ON f.id = e.feed_id"
            + " LEFT JOIN playback_progress p ON p.episode_id = e.id"
            + " LEFT JOIN download_tasks d ON d.episode_id = e.id"
            + " WHERE i.archived_at IS NULL AND e.in_feed = 1"
            + " AND (:feedId = 0 OR e.feed_id = :feedId)"
            + " AND (:category IS NULL"
            + "   OR (:category = :uncategorized"
            + "       AND e.feed_id NOT IN (SELECT feed_id FROM feed_categories))"
            + "   OR (:category <> :uncategorized"
            + "       AND e.feed_id IN (SELECT feed_id FROM feed_categories WHERE category = :category)))"
            + " ORDER BY e.published_at DESC, e.id DESC"
            + " LIMIT :limit OFFSET :offset")
    LiveData<List<InboxRow>> observeInbox(long feedId, String category, String uncategorized,
                                          int limit, int offset);

    /** 未读（未归档且仍在订阅源中）条目数。 */
    @Query("SELECT COUNT(*) FROM inbox_entries i"
            + " JOIN episodes e ON e.id = i.episode_id"
            + " WHERE i.archived_at IS NULL AND e.in_feed = 1")
    LiveData<Integer> observeUnreadCount();

    /** 未读条目数（阻塞读，用于通知聚合）。 */
    @Query("SELECT COUNT(*) FROM inbox_entries i"
            + " JOIN episodes e ON e.id = i.episode_id"
            + " WHERE i.archived_at IS NULL AND e.in_feed = 1")
    int countUnread();

    /** 未读记录的订阅 id 与剧集 id（用于按播客汇总更新通知）。 */
    @Query("SELECT e.feed_id AS feed_id, i.episode_id AS episode_id FROM inbox_entries i"
            + " JOIN episodes e ON e.id = i.episode_id"
            + " WHERE i.archived_at IS NULL AND e.in_feed = 1")
    List<InboxFeedEpisode> getUnreadFeedEpisodes();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(InboxEntryEntity entry);

    /** 仅当入库时间不早于基线时写入收件箱；重复剧集忽略（保证幂等）。 */
    @Query("INSERT OR IGNORE INTO inbox_entries (episode_id, archived_at, received_at)"
            + " SELECT :episodeId, NULL, :receivedAt WHERE :receivedAt >= :baseline")
    void insertIfEligible(long episodeId, long baseline, long receivedAt);

    @Query("UPDATE inbox_entries SET archived_at = :timestamp"
            + " WHERE episode_id = :episodeId AND archived_at IS NULL")
    void archive(long episodeId, long timestamp);

    @Query("UPDATE inbox_entries SET archived_at = :timestamp WHERE archived_at IS NULL")
    void archiveAll(long timestamp);

    @Query("UPDATE inbox_entries SET archived_at = NULL WHERE episode_id = :episodeId")
    void restore(long episodeId);
}
