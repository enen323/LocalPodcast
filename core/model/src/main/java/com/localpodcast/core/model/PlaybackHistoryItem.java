package com.localpodcast.core.model;

/**
 * 播放历史条目：同一剧集的多次收听会话合并为一条。
 */
public final class PlaybackHistoryItem {

    private final long episodeId;
    private final String title;
    private final long feedId;
    private final String feedTitle;
    private final Long publishedAt;
    private final Long durationMs;
    private final String imageUrl;
    private final long lastListenedAt;
    private final int sessionCount;
    private final long totalListenedMs;
    private final long lastPositionMs;

    public PlaybackHistoryItem(long episodeId, String title, long feedId, String feedTitle,
                               Long publishedAt, Long durationMs, String imageUrl,
                               long lastListenedAt, int sessionCount, long totalListenedMs,
                               long lastPositionMs) {
        this.episodeId = episodeId;
        this.title = title;
        this.feedId = feedId;
        this.feedTitle = feedTitle;
        this.publishedAt = publishedAt;
        this.durationMs = durationMs;
        this.imageUrl = imageUrl;
        this.lastListenedAt = lastListenedAt;
        this.sessionCount = Math.max(0, sessionCount);
        this.totalListenedMs = Math.max(0L, totalListenedMs);
        this.lastPositionMs = Math.max(0L, lastPositionMs);
    }

    /** 剧集 id。 */
    public long getEpisodeId() {
        return episodeId;
    }

    /** 剧集标题。 */
    public String getTitle() {
        return title;
    }

    /** 所属订阅 id。 */
    public long getFeedId() {
        return feedId;
    }

    /** 所属订阅标题。 */
    public String getFeedTitle() {
        return feedTitle;
    }

    /** 发布时间（毫秒）。 */
    public Long getPublishedAt() {
        return publishedAt;
    }

    /** 媒体时长（毫秒）。 */
    public Long getDurationMs() {
        return durationMs;
    }

    /** 剧集封面地址。 */
    public String getImageUrl() {
        return imageUrl;
    }

    /** 最近一次收听时间（毫秒）。 */
    public long getLastListenedAt() {
        return lastListenedAt;
    }

    /** 累计收听次数（会话数）。 */
    public int getSessionCount() {
        return sessionCount;
    }

    /** 累计收听时长（毫秒）。 */
    public long getTotalListenedMs() {
        return totalListenedMs;
    }

    /** 最近一次会话到达的最大播放位置（毫秒）。 */
    public long getLastPositionMs() {
        return lastPositionMs;
    }
}
