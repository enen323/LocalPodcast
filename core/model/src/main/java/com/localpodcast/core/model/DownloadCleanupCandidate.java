package com.localpodcast.core.model;

/**
 * 自动清理候选剧集：已下载完成且附带播放状态与收藏标记。
 */
public final class DownloadCleanupCandidate {

    private final long episodeId;
    private final long feedId;
    private final String episodeTitle;
    private final boolean completed;
    private final Long lastPlayedAt;
    private final boolean favorite;
    private final Long publishedAt;

    public DownloadCleanupCandidate(long episodeId, long feedId, String episodeTitle, boolean completed,
                                    Long lastPlayedAt, boolean favorite, Long publishedAt) {
        this.episodeId = episodeId;
        this.feedId = feedId;
        this.episodeTitle = episodeTitle;
        this.completed = completed;
        this.lastPlayedAt = lastPlayedAt;
        this.favorite = favorite;
        this.publishedAt = publishedAt;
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

    /** 是否已听完。 */
    public boolean isCompleted() {
        return completed;
    }

    /** 最后播放时间戳。 */
    public Long getLastPlayedAt() {
        return lastPlayedAt;
    }

    /** 是否收藏（收藏项不参与自动清理）。 */
    public boolean isFavorite() {
        return favorite;
    }

    /** 发布时间戳。 */
    public Long getPublishedAt() {
        return publishedAt;
    }
}
