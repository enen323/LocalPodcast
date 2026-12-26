package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.DownloadCandidate;
import com.localpodcast.core.model.DownloadCleanupCandidate;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;

import java.util.List;

/**
 * 下载任务仓库接口（实现位于数据库层）。
 *
 * <p>写操作全部经由实现内部的单线程写队列串行执行，调用方需在后台线程调用；
 * 读操作以 Room LiveData 暴露，界面只读观察。
 */
public interface DownloadRepository {

    // ------------------------------------------------------------ 观察

    /** 观察全部下载任务（按创建时间升序）。 */
    LiveData<List<DownloadTaskItem>> observeTasks();

    /** 观察已用空间（字节），按本地文件实际大小汇总。 */
    LiveData<Long> observeUsedBytes();

    // ------------------------------------------------------------ 查询

    /** 查询下载任务条目；没有记录时返回 null。 */
    DownloadTaskItem findTask(long episodeId);

    /** 查询下载状态；没有记录时返回 null。 */
    DownloadState findState(long episodeId);

    /** 已用空间（字节）。 */
    long getUsedBytes();

    /** 排队中的剧集 id（按入队时间升序）。 */
    List<Long> findQueuedEpisodeIds();

    /** 最久未开始的排队任务 id；没有排队任务时返回 null。 */
    Long findOldestQueuedEpisodeId();

    /**
     * 可淘汰的已完成下载（按最近最少使用排序，最旧优先）。
     *
     * @param protectedEpisodeIds 受保护的剧集 id（正在播放等），不参与淘汰
     */
    List<DownloadTaskItem> findEvictionCandidates(List<Long> protectedEpisodeIds);

    /** 可下载的剧集 id（订阅下未下载的剧集）；feedId ≤ 0 表示全部订阅。 */
    List<Long> findEpisodeIdsToDownload(long feedId);

    /** 自动下载候选剧集：订阅下、开启之后新增、音频、未下载。 */
    List<DownloadCandidate> findAutoDownloadCandidates(long feedId, long sinceTimestamp);

    /**
     * 把失败的任务移到队尾，避免阻塞后续任务。
     */
    void moveToQueueTail(long episodeId, long now);

    /** 全部下载任务（阻塞读）。 */
    List<DownloadTaskItem> findAllTasks();

    /** 自动清理候选：已下载完成且附带播放状态与收藏标记。 */
    List<DownloadCleanupCandidate> findCleanupCandidates();

    /** 查询剧集所属订阅 id；剧集不存在时返回 0。 */
    long getFeedIdOfEpisode(long episodeId);

    /** 查询剧集已下载完成的本地文件路径；不可用时返回 null。 */
    String findLocalFilePath(long episodeId);

    // ------------------------------------------------------------ 状态写入

    /** 标记为排队中；已有任务不会被重置（保留重试计数与已下载字节）。 */
    void markQueued(long episodeId, long now);

    /**
     * 标记为排队中并记录原因（例如等待网络）。
     *
     * <p>已有任务不会被重置（保留重试计数与已下载字节）；已经完成的任务保持完成状态。
     */
    void markQueuedWithReason(long episodeId, String reason, long now);

    /** 标记为下载中。 */
    void markDownloading(long episodeId, long now);

    /** 标记为已暂停。 */
    void markPaused(long episodeId, long now);

    /** 标记为失败并记录可读原因。 */
    void markFailed(long episodeId, String reason, long now);

    /** 标记为下载完成并记录本地文件路径。 */
    void markCompleted(long episodeId, String localPath, long totalBytes, String etag,
                       String lastModified, long now);

    /**
     * 更新下载进度、本地文件路径与校验器信息。
     *
     * <p>本地文件路径在开始下载时即写入，便于统计已用空间与启动对账。
     */
    void updateProgress(long episodeId, long bytesDownloaded, long totalBytes, String localPath,
                         String etag, String lastModified, long now);

    /** 删除下载记录（回到未下载）。 */
    void removeTask(long episodeId);

    /** 记录访问时间，用于 LRU 淘汰排序。 */
    void touchAccessed(long episodeId, long now);

    /** 累加重试次数并返回新的次数。 */
    int incrementAttempt(long episodeId, long now);

    /** 重置重试计数（手动重试）。 */
    void resetAttempt(long episodeId, long now);

    /**
     * 把进程被杀后残留的"下载中"任务复位为排队中，等待重新调度。
     *
     * @return 被复位的任务数量
     */
    int resetStaleDownloading(long now);

    /**
     * 准入控制：检查并发名额与排队顺序后把任务置为下载中。
     *
     * @param episodeId     剧集 id
     * @param maxConcurrent 最大并发数
     * @param now           当前时间戳
     * @return 允许开始下载时返回 true
     */
    boolean tryAdmit(long episodeId, int maxConcurrent, long now);
}
