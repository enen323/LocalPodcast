package com.localpodcast.core.model;

/**
 * 下载任务条目：任务状态 + 剧集信息 + 本地文件信息。
 *
 * <p>下载管理页与节目列表共用同一份条目模型，界面只读观察 Room 推送的快照。
 */
public final class DownloadTaskItem {

    private final long episodeId;
    private final long feedId;
    private final String episodeTitle;
    private final String feedTitle;
    private final DownloadState state;
    private final long bytesDownloaded;
    private final long totalBytes;
    private final String localPath;
    private final String errorMessage;
    private final int attemptCount;
    private final long createdAt;
    private final long updatedAt;
    private final Long lastAccessedAt;
    private final String etag;
    private final String lastModified;

    public DownloadTaskItem(long episodeId, long feedId, String episodeTitle, String feedTitle,
                            DownloadState state, long bytesDownloaded, long totalBytes, String localPath,
                            String errorMessage, int attemptCount, long createdAt, long updatedAt,
                            Long lastAccessedAt, String etag, String lastModified) {
        this.episodeId = episodeId;
        this.feedId = feedId;
        this.episodeTitle = episodeTitle;
        this.feedTitle = feedTitle;
        this.state = state;
        this.bytesDownloaded = bytesDownloaded;
        this.totalBytes = totalBytes;
        this.localPath = localPath;
        this.errorMessage = errorMessage;
        this.attemptCount = attemptCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.lastAccessedAt = lastAccessedAt;
        this.etag = etag;
        this.lastModified = lastModified;
    }

    /** 服务器返回的 ETag，用于续传有效性校验。 */
    public String getEtag() {
        return etag;
    }

    /** 服务器返回的 Last-Modified，用于续传有效性校验。 */
    public String getLastModified() {
        return lastModified;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public long getFeedId() {
        return feedId;
    }

    public String getEpisodeTitle() {
        return episodeTitle;
    }

    public String getFeedTitle() {
        return feedTitle;
    }

    public DownloadState getState() {
        return state;
    }

    public long getBytesDownloaded() {
        return bytesDownloaded;
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public String getLocalPath() {
        return localPath;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public Long getLastAccessedAt() {
        return lastAccessedAt;
    }

    /** 是否处于活动状态（排队中或下载中）。 */
    public boolean isActive() {
        return state == DownloadState.QUEUED || state == DownloadState.DOWNLOADING;
    }

    /** 是否已下载完成。 */
    public boolean isCompleted() {
        return state == DownloadState.COMPLETED;
    }

    /** 下载进度百分比（0~100）；总大小未知时按已开始记 50%。 */
    public int getProgressPercent() {
        if (state == DownloadState.COMPLETED) {
            return 100;
        }
        if (totalBytes <= 0L) {
            return bytesDownloaded > 0L ? 50 : 0;
        }
        long percent = bytesDownloaded * 100L / totalBytes;
        if (percent < 0L) {
            return 0;
        }
        return (int) Math.min(100L, Math.max(0L, percent));
    }
}
