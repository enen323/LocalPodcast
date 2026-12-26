package com.localpodcast.core.model;

/**
 * 未听列表条目：未完成（{@code completed=false} 或没有进度记录）的已订阅剧集。
 */
public final class UnplayedEpisode {

    private final long episodeId;
    private final String title;
    private final long feedId;
    private final String feedTitle;
    private final Long publishedAt;
    private final Long durationMs;
    private final long positionMs;

    public UnplayedEpisode(long episodeId, String title, long feedId, String feedTitle,
                           Long publishedAt, Long durationMs, long positionMs) {
        this.episodeId = episodeId;
        this.title = title;
        this.feedId = feedId;
        this.feedTitle = feedTitle;
        this.publishedAt = publishedAt;
        this.durationMs = durationMs;
        this.positionMs = Math.max(0L, positionMs);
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

    /** 已播放位置（毫秒）；没有进度记录时为 0。 */
    public long getPositionMs() {
        return positionMs;
    }
}
