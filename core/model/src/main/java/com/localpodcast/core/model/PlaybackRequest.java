package com.localpodcast.core.model;

/**
 * 播放请求：播放某个剧集，并从指定位置开始。
 */
public final class PlaybackRequest {

    private final long episodeId;
    private final long startPositionMs;

    public PlaybackRequest(long episodeId, long startPositionMs) {
        this.episodeId = episodeId;
        this.startPositionMs = Math.max(0L, startPositionMs);
    }

    /** 剧集 id。 */
    public long getEpisodeId() {
        return episodeId;
    }

    /** 起始播放位置（毫秒）。 */
    public long getStartPositionMs() {
        return startPositionMs;
    }
}
