package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.DownloadCleanupRow;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.DownloadTaskRow;

import java.util.List;

/**
 * 下载任务的读写接口。
 *
 * <p>状态以枚举名落库（{@code QUEUED/DOWNLOADING/PAUSED/FAILED/COMPLETED}），
 * 查询口径与界面展示一致：已完成即代表本地文件可用，实际大小由仓库层按文件统计。
 */
@Dao
public interface DownloadTaskDao {

    /** 全部下载任务（按创建时间升序）。 */
    @Query("SELECT * FROM download_tasks ORDER BY created_at ASC, episode_id ASC")
    LiveData<List<DownloadTaskEntity>> observeAll();

    /** 全部下载任务联表行（任务 + 剧集标题 + 订阅标题）。 */
    @Query("SELECT d.*, e.title AS episode_title, e.feed_id AS feed_id, f.title AS feed_title"
            + " FROM download_tasks d"
            + " INNER JOIN episodes e ON e.id = d.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " ORDER BY d.created_at ASC, d.episode_id ASC")
    LiveData<List<DownloadTaskRow>> observeRows();

    /** 单个下载任务。 */
    @Query("SELECT * FROM download_tasks WHERE episode_id = :episodeId")
    DownloadTaskEntity findByEpisode(long episodeId);

    /** 单个下载任务联表行。 */
    @Query("SELECT d.*, e.title AS episode_title, e.feed_id AS feed_id, f.title AS feed_title"
            + " FROM download_tasks d"
            + " INNER JOIN episodes e ON e.id = d.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " WHERE d.episode_id = :episodeId")
    DownloadTaskRow findRow(long episodeId);

    /** 全部下载任务联表行（阻塞读）。 */
    @Query("SELECT d.*, e.title AS episode_title, e.feed_id AS feed_id, f.title AS feed_title"
            + " FROM download_tasks d"
            + " INNER JOIN episodes e ON e.id = d.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " ORDER BY d.created_at ASC, d.episode_id ASC")
    List<DownloadTaskRow> getRows();

    /** 排队中的剧集 id（按入队时间升序）。 */
    @Query("SELECT episode_id FROM download_tasks WHERE state = 'QUEUED'"
            + " ORDER BY created_at ASC, episode_id ASC")
    List<Long> getQueuedEpisodeIds();

    /** 最久未开始的排队任务 id。 */
    @Query("SELECT episode_id FROM download_tasks WHERE state = 'QUEUED'"
            + " ORDER BY created_at ASC, episode_id ASC LIMIT 1")
    Long getOldestQueuedEpisodeId();

    /** 正在下载的任务数（排除指定剧集）。 */
    @Query("SELECT COUNT(*) FROM download_tasks WHERE state = 'DOWNLOADING' AND episode_id != :episodeId")
    int countDownloadingExcept(long episodeId);

    /**
     * 可淘汰的已完成下载：按最近最少使用排序（最旧优先）。
     *
     * <p>{@code protectedIds} 不应为空，调用方需在无保护项时传入占位值，
     * 以避免生成空集合导致的 SQL 语义问题。
     */
    @Query("SELECT d.*, e.title AS episode_title, e.feed_id AS feed_id, f.title AS feed_title"
            + " FROM download_tasks d"
            + " INNER JOIN episodes e ON e.id = d.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " LEFT JOIN playback_progress p ON p.episode_id = d.episode_id"
            + " WHERE d.state = 'COMPLETED'"
            + " AND d.episode_id NOT IN (:protectedIds)"
            + " ORDER BY COALESCE(d.last_accessed_at, p.last_played_at, d.updated_at) ASC,"
            + " d.episode_id ASC")
    List<DownloadTaskRow> getEvictionCandidates(List<Long> protectedIds);

    /** 已完成下载的剧集 id。 */
    @Query("SELECT episode_id FROM download_tasks WHERE state = 'COMPLETED'")
    List<Long> getCompletedEpisodeIds();

    /** 已完成下载的本地文件路径。 */
    @Query("SELECT local_path FROM download_tasks WHERE state = 'COMPLETED' AND local_path IS NOT NULL")
    List<String> getCompletedPaths();

    /**
     * 自动清理候选行：已下载完成的剧集 + 播放状态 + 收藏标记。
     */
    @Query("SELECT d.*, e.title AS episode_title, e.feed_id AS feed_id, e.favorite AS favorite,"
            + " e.published_at AS published_at, p.completed AS completed,"
            + " p.last_played_at AS last_played_at"
            + " FROM download_tasks d"
            + " INNER JOIN episodes e ON e.id = d.episode_id"
            + " LEFT JOIN playback_progress p ON p.episode_id = d.episode_id"
            + " WHERE d.state = 'COMPLETED'"
            + " ORDER BY e.feed_id ASC, e.published_at DESC, d.episode_id ASC")
    List<DownloadCleanupRow> getCleanupRows();

    /** 把失败的任务移到队尾，避免阻塞后续任务。 */
    @Query("UPDATE download_tasks SET state = 'QUEUED', created_at = :now, updated_at = :now"
            + " WHERE episode_id = :episodeId")
    void moveToQueueTail(long episodeId, long now);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DownloadTaskEntity task);

    @Query("DELETE FROM download_tasks WHERE episode_id = :episodeId")
    int deleteByEpisode(long episodeId);

    /** 更新状态。 */
    @Query("UPDATE download_tasks SET state = :state, updated_at = :now WHERE episode_id = :episodeId")
    void updateState(long episodeId, String state, long now);

    /** 更新进度、校验器与本地路径。 */
    @Query("UPDATE download_tasks SET bytes_downloaded = :bytes, total_bytes = :total,"
            + " local_path = :localPath, etag = :etag, last_modified = :lastModified,"
            + " updated_at = :now WHERE episode_id = :episodeId")
    void updateProgress(long episodeId, long bytes, long total, String localPath, String etag,
                         String lastModified, long now);

    /** 标记完成。 */
    @Query("UPDATE download_tasks SET state = 'COMPLETED', bytes_downloaded = :bytes,"
            + " total_bytes = :total, local_path = :localPath, etag = :etag,"
            + " last_modified = :lastModified, error_message = NULL, updated_at = :now"
            + " WHERE episode_id = :episodeId")
    void markCompleted(long episodeId, long bytes, long total, String localPath, String etag,
                       String lastModified, long now);

    /** 标记失败并记录原因。 */
    @Query("UPDATE download_tasks SET state = 'FAILED', error_message = :reason, updated_at = :now"
            + " WHERE episode_id = :episodeId")
    void markFailed(long episodeId, String reason, long now);

    /** 累加重试次数。 */
    @Query("UPDATE download_tasks SET attempt_count = attempt_count + 1, updated_at = :now"
            + " WHERE episode_id = :episodeId")
    void incrementAttempt(long episodeId, long now);

    /** 重置重试计数。 */
    @Query("UPDATE download_tasks SET attempt_count = 0, updated_at = :now WHERE episode_id = :episodeId")
    void resetAttempt(long episodeId, long now);

    /** 记录访问时间。 */
    @Query("UPDATE download_tasks SET last_accessed_at = :now, updated_at = :now"
            + " WHERE episode_id = :episodeId")
    void touchAccessed(long episodeId, long now);

    /** 把残留的"下载中"任务复位为排队中（进程被杀后的恢复）。 */
    @Query("UPDATE download_tasks SET state = 'QUEUED', updated_at = :now WHERE state = 'DOWNLOADING'")
    int resetStaleDownloading(long now);
}
