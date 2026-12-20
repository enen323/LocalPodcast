package com.localpodcast.core.model;

/**
 * 剧集列表条目：剧集本体 + 所属订阅 + 播放进度 + 下载状态。
 *
 * <p>列表项需要的全部信息都在这里，避免界面层再拼接多张表的数据。
 */
public final class EpisodeItem {

    private final Episode episode;
    private final String feedTitle;
    private final long positionMs;
    private final boolean completed;
    private final DownloadState downloadState;
    private final String localPath;
    private final boolean localFileExists;

    public EpisodeItem(Episode episode, String feedTitle, long positionMs, boolean completed,
                       DownloadState downloadState, String localPath, boolean localFileExists) {
        this.episode = episode;
        this.feedTitle = feedTitle;
        this.positionMs = positionMs;
        this.completed = completed;
        this.downloadState = downloadState;
        this.localPath = localPath;
        this.localFileExists = localFileExists;
    }

    public Episode getEpisode() {
        return episode;
    }

    /** 剧集 id。 */
    public long getEpisodeId() {
        return episode == null ? 0L : episode.id;
    }

    /** 所属订阅标题。 */
    public String getFeedTitle() {
        return feedTitle;
    }

    /** 已播放位置（毫秒），没有进度记录时为 0。 */
    public long getPositionMs() {
        return positionMs;
    }

    /** 是否已听完。 */
    public boolean isCompleted() {
        return completed;
    }

    /** 下载状态，没有下载记录时为 null。 */
    public DownloadState getDownloadState() {
        return downloadState;
    }

    /** 下载文件路径。 */
    public String getLocalPath() {
        return localPath;
    }

    /** 本地文件是否校验存在。 */
    public boolean isLocalFileExists() {
        return localFileExists;
    }

    /** 是否已下载：下载任务完成且本地文件存在。 */
    public boolean isDownloaded() {
        return downloadState == DownloadState.COMPLETED && localFileExists;
    }

    /** 是否未听：没有进度记录或未完成。 */
    public boolean isUnplayed() {
        return !completed;
    }

    /** 是否收藏。 */
    public boolean isFavorite() {
        return episode != null && episode.favorite;
    }

    /** 是否视频剧集。 */
    public boolean isVideo() {
        return episode != null && episode.mediaKind == MediaKind.VIDEO;
    }

    /** 是否具备可播放的媒体地址。 */
    public boolean isPlayable() {
        return episode != null && episode.isPlayable();
    }

    /**
     * 收听进度百分比（0~100）。
     *
     * <p>时长未知时按“已开始未完成”记为部分进度：已开始记 50%，未开始记 0%。
     */
    public int getProgressPercent() {
        Long duration = episode == null ? null : episode.durationMs;
        if (completed) {
            return 100;
        }
        if (duration == null || duration <= 0L) {
            return positionMs > 0L ? 50 : 0;
        }
        long percent = positionMs * 100L / duration;
        if (percent < 0L) {
            return 0;
        }
        return (int) Math.min(100L, percent);
    }
}
