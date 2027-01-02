package com.localpodcast.core.model;

/**
 * 精彩片段剪藏：记录剧集中的一段起止时间（毫秒）及说明。
 */
public final class Clip {

    private final long id;
    private final long episodeId;
    private final long startMs;
    private final long endMs;
    private final String title;
    private final String note;
    private final long createdAt;
    private final long updatedAt;

    public Clip(long id, long episodeId, long startMs, long endMs, String title, String note,
                long createdAt, long updatedAt) {
        this.id = id;
        this.episodeId = episodeId;
        this.startMs = startMs;
        this.endMs = endMs;
        this.title = title == null ? "" : title;
        this.note = note == null ? "" : note;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getId() {
        return id;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public long getStartMs() {
        return startMs;
    }

    public long getEndMs() {
        return endMs;
    }

    public String getTitle() {
        return title;
    }

    public String getNote() {
        return note;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    /** 片段时长（毫秒）。 */
    public long getDurationMs() {
        return Math.max(0L, endMs - startMs);
    }
}
