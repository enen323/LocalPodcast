package com.localpodcast.core.model;

/**
 * 队列条目视图：队列项 + 剧集摘要。
 */
public final class QueueEntry {

    private final long episodeId;
    private final String title;
    private final String feedTitle;
    private final int position;
    private final long addedAt;
    private final long durationMs;

    public QueueEntry(long episodeId, String title, String feedTitle, int position,
                      long addedAt, long durationMs) {
        this.episodeId = episodeId;
        this.title = title == null ? "" : title;
        this.feedTitle = feedTitle == null ? "" : feedTitle;
        this.position = position;
        this.addedAt = addedAt;
        this.durationMs = durationMs;
    }

    /** 剧集 id。 */
    public long getEpisodeId() {
        return episodeId;
    }

    /** 剧集标题。 */
    public String getTitle() {
        return title;
    }

    /** 所属订阅标题。 */
    public String getFeedTitle() {
        return feedTitle;
    }

    /** 队列位置（升序）。 */
    public int getPosition() {
        return position;
    }

    /** 入队时间戳（毫秒）。 */
    public long getAddedAt() {
        return addedAt;
    }

    /** 剧集时长（毫秒）。 */
    public long getDurationMs() {
        return durationMs;
    }
}
