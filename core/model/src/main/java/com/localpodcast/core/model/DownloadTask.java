package com.localpodcast.core.model;

/**
 * 下载任务领域模型，对应 {@code download_tasks} 表。
 */
public class DownloadTask {

    /** 剧集 id（主键）。 */
    public long episodeId;

    /** 下载状态。 */
    public DownloadState state = DownloadState.QUEUED;

    /** 已下载字节数。 */
    public long bytesDownloaded;

    /** 总字节数，未知时为 0。 */
    public long totalBytes;

    /** 服务器返回的 ETag，用于校验续传有效性。 */
    public String etag;

    /** 服务器返回的 Last-Modified。 */
    public String lastModified;

    /** 本地文件路径。 */
    public String localPath;

    /** 已重试次数。 */
    public int attemptCount;

    /** 失败原因。 */
    public String errorMessage;

    /** 创建时间戳（毫秒）。 */
    public long createdAt;

    /** 更新时间戳（毫秒）。 */
    public long updatedAt;

    /** 最后访问时间戳（毫秒），用于 LRU 淘汰。 */
    public Long lastAccessedAt;
}
