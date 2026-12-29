package com.localpodcast.core.model;

/**
 * 时间点书签：记录某期剧集中的一个播放位置与可选备注。
 */
public final class Bookmark {

    private final long id;
    private final long episodeId;
    private final long positionMs;
    private final String title;
    private final String note;
    private final long createdAt;
    private final long updatedAt;

    public Bookmark(long id, long episodeId, long positionMs, String title, String note,
                    long createdAt, long updatedAt) {
        this.id = id;
        this.episodeId = episodeId;
        this.positionMs = Math.max(0L, positionMs);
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

    public long getPositionMs() {
        return positionMs;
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
}
