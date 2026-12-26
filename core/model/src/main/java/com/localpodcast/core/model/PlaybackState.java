package com.localpodcast.core.model;

/**
 * 播放状态快照（不可变）。
 *
 * <p>由服务端驱动，界面只读观察，保证迷你播放条与全屏播放器状态一致。
 */
public final class PlaybackState {

    private final long episodeId;
    private final String title;
    private final String feedTitle;
    private final String artworkUrl;
    private final boolean playing;
    private final long positionMs;
    private final long durationMs;
    private final long bufferedPositionMs;
    private final float speed;
    private final PlaybackStatus status;
    private final PlaybackError error;

    public PlaybackState(long episodeId, String title, String feedTitle, String artworkUrl,
                         boolean playing, long positionMs, long durationMs, long bufferedPositionMs,
                         float speed, PlaybackStatus status, PlaybackError error) {
        this.episodeId = episodeId;
        this.title = title;
        this.feedTitle = feedTitle;
        this.artworkUrl = artworkUrl;
        this.playing = playing;
        this.positionMs = positionMs;
        this.durationMs = durationMs;
        this.bufferedPositionMs = bufferedPositionMs;
        this.speed = speed;
        this.status = status == null ? PlaybackStatus.IDLE : status;
        this.error = error;
    }

    /** 当前剧集 id；0 表示没有播放内容。 */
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

    /** 封面地址。 */
    public String getArtworkUrl() {
        return artworkUrl;
    }

    /** 是否正在播放。 */
    public boolean isPlaying() {
        return playing;
    }

    /** 当前播放位置（毫秒）。 */
    public long getPositionMs() {
        return positionMs;
    }

    /** 媒体总时长（毫秒）。 */
    public long getDurationMs() {
        return durationMs;
    }

    /** 已缓冲到的位置（毫秒）。 */
    public long getBufferedPositionMs() {
        return bufferedPositionMs;
    }

    /** 当前倍速。 */
    public float getSpeed() {
        return speed;
    }

    /** 播放器状态。 */
    public PlaybackStatus getStatus() {
        return status;
    }

    /** 当前错误；无错误时为 null。 */
    public PlaybackError getError() {
        return error;
    }

    /** 是否缓冲中。 */
    public boolean isBuffering() {
        return status == PlaybackStatus.BUFFERING;
    }

    /** 是否有播放内容（迷你播放条据此显示或隐藏）。 */
    public boolean hasContent() {
        return episodeId > 0L;
    }

    /** 空状态：没有播放内容。 */
    public static PlaybackState empty() {
        return new PlaybackState(0L, null, null, null, false, 0L, 0L, 0L,
                PlaybackSpeed.DEFAULT, PlaybackStatus.IDLE, null);
    }
}
