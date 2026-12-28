package com.localpodcast.core.model.knowledge;

/**
 * 带时间戳的转写分块：本地检索（RAG）与话题切章节的最小单位。
 */
public final class TranscriptChunk {

    private final long episodeId;
    private final long feedId;
    private final long startMs;
    private final long endMs;
    private final String text;

    public TranscriptChunk(long episodeId, long feedId, long startMs, long endMs, String text) {
        this.episodeId = episodeId;
        this.feedId = feedId;
        this.startMs = Math.max(0L, startMs);
        this.endMs = Math.max(this.startMs, endMs);
        this.text = text == null ? "" : text.trim();
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public long getFeedId() {
        return feedId;
    }

    public long getStartMs() {
        return startMs;
    }

    public long getEndMs() {
        return endMs;
    }

    public String getText() {
        return text;
    }
}
