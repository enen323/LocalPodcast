package com.localpodcast.core.model;

/**
 * 笔记关联：在两个不同剧集之间建立关联并附带说明。
 *
 * <p>{@code relatedEpisodeId} / {@code relatedEpisodeTitle} 为从当前剧集视角看到的另一端。
 */
public final class EpisodeRelation {

    private final long id;
    private final long episodeId;
    private final long relatedEpisodeId;
    private final String relatedEpisodeTitle;
    private final String note;
    private final long createdAt;

    public EpisodeRelation(long id, long episodeId, long relatedEpisodeId,
                           String relatedEpisodeTitle, String note, long createdAt) {
        this.id = id;
        this.episodeId = episodeId;
        this.relatedEpisodeId = relatedEpisodeId;
        this.relatedEpisodeTitle = relatedEpisodeTitle == null ? "" : relatedEpisodeTitle;
        this.note = note == null ? "" : note;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public long getRelatedEpisodeId() {
        return relatedEpisodeId;
    }

    public String getRelatedEpisodeTitle() {
        return relatedEpisodeTitle;
    }

    public String getNote() {
        return note;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
