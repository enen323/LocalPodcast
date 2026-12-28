package com.localpodcast.core.model;

/**
 * 收件箱列表条目：剧集 + 所属订阅信息 + 收件箱状态。
 *
 * <p>已读归档与播放进度、收藏互相独立。
 */
public final class InboxItem {

    private final Episode episode;
    private final String feedTitle;
    private final String feedImageUrl;
    private final boolean completed;
    private final DownloadState downloadState;
    private final long receivedAt;
    private final Long archivedAt;

    public InboxItem(Episode episode, String feedTitle, String feedImageUrl, boolean completed,
                     DownloadState downloadState, long receivedAt, Long archivedAt) {
        this.episode = episode;
        this.feedTitle = feedTitle;
        this.feedImageUrl = feedImageUrl;
        this.completed = completed;
        this.downloadState = downloadState;
        this.receivedAt = receivedAt;
        this.archivedAt = archivedAt;
    }

    public Episode getEpisode() {
        return episode;
    }

    public long getEpisodeId() {
        return episode == null ? 0L : episode.id;
    }

    public long getFeedId() {
        return episode == null ? 0L : episode.feedId;
    }

    public String getFeedTitle() {
        return feedTitle;
    }

    public String getFeedImageUrl() {
        return feedImageUrl;
    }

    public boolean isCompleted() {
        return completed;
    }

    public boolean isUnplayed() {
        return !completed;
    }

    public DownloadState getDownloadState() {
        return downloadState;
    }

    public boolean isDownloaded() {
        return downloadState == DownloadState.COMPLETED;
    }

    public long getReceivedAt() {
        return receivedAt;
    }

    public Long getArchivedAt() {
        return archivedAt;
    }
}
