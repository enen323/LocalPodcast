package com.localpodcast.core.model.repository;

/**
 * 下载服务契约（实现位于下载模块）：界面层的下载操作入口。
 *
 * <p>方法内部会同步调度后台任务，调用方应在后台线程调用。
 */
public interface DownloadService {

    /**
     * 入队下载单个剧集；重复调用不会产生重复任务。
     */
    void enqueue(long episodeId);

    /**
     * 入队下载订阅下全部未下载剧集。
     *
     * @param feedId 订阅 id，≤ 0 表示全部订阅
     */
    void enqueueAll(long feedId);

    /** 暂停下载（保留已下载字节与分片文件）。 */
    void pause(long episodeId);

    /** 继续下载（从已下载字节续传）。 */
    void resume(long episodeId);

    /** 取消下载并删除分片文件，状态回到未下载。 */
    void cancel(long episodeId);

    /** 删除已完成的下载（删除本地文件，状态回到未下载）。 */
    void deleteDownload(long episodeId);

    /** 手动重试失败的任务（重置重试计数）。 */
    void retry(long episodeId);

    /** 调整存储配额；调低后立即触发淘汰。 */
    void setQuotaBytes(long quotaBytes);
}
