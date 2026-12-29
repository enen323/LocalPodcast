package com.localpodcast.core.model;

/**
 * 听后笔记：每期剧集独立一份，随剧集生命周期保存。
 */
public final class EpisodeNote {

    private final long episodeId;
    private final String content;
    private final long updatedAt;

    public EpisodeNote(long episodeId, String content, long updatedAt) {
        this.episodeId = episodeId;
        this.content = content == null ? "" : content;
        this.updatedAt = updatedAt;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public String getContent() {
        return content;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }
}
