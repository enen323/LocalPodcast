package com.localpodcast.feature.player;

import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.model.PlaybackStatus;
import com.localpodcast.core.model.SleepTimerOption;

/**
 * 播放器页界面状态（不可变快照）。
 *
 * <p>由播放核心状态、章节、字幕、定时与队列等信息汇总而成；
 * 界面只读观察该状态，不自行维护播放相关的临时状态，
 * 因此旋转或界面重建后不会出现状态漂移。
 */
public final class PlayerUiState {

    private final long episodeId;
    private final String title;
    private final String feedTitle;
    private final String artworkUrl;
    private final boolean playing;
    private final long positionMs;
    private final long durationMs;
    private final float speed;
    private final PlaybackStatus status;
    private final PlaybackError error;
    private final boolean subtitlesEnabled;
    private final boolean hasSubtitles;
    private final String subtitleText;
    private final SleepTimerOption sleepTimerOption;
    private final long sleepTimerRemainingMs;
    private final boolean hasChapters;
    private final int currentChapterIndex;
    private final int queueSize;
    private final DownloadState downloadState;

    public PlayerUiState(long episodeId, String title, String feedTitle, String artworkUrl,
                         boolean playing, long positionMs, long durationMs, float speed,
                         PlaybackStatus status, PlaybackError error, boolean subtitlesEnabled,
                         boolean hasSubtitles, String subtitleText,
                         SleepTimerOption sleepTimerOption, long sleepTimerRemainingMs,
                         boolean hasChapters, int currentChapterIndex, int queueSize,
                         DownloadState downloadState) {
        this.episodeId = episodeId;
        this.title = title;
        this.feedTitle = feedTitle;
        this.artworkUrl = artworkUrl;
        this.playing = playing;
        this.positionMs = positionMs;
        this.durationMs = durationMs;
        this.speed = speed;
        this.status = status == null ? PlaybackStatus.IDLE : status;
        this.error = error;
        this.subtitlesEnabled = subtitlesEnabled;
        this.hasSubtitles = hasSubtitles;
        this.subtitleText = subtitleText;
        this.sleepTimerOption = sleepTimerOption == null ? SleepTimerOption.OFF : sleepTimerOption;
        this.sleepTimerRemainingMs = sleepTimerRemainingMs;
        this.hasChapters = hasChapters;
        this.currentChapterIndex = currentChapterIndex;
        this.queueSize = queueSize;
        this.downloadState = downloadState;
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

    /** 字幕是否开启。 */
    public boolean isSubtitlesEnabled() {
        return subtitlesEnabled;
    }

    /** 是否存在可用字幕。 */
    public boolean hasSubtitles() {
        return hasSubtitles;
    }

    /** 当前字幕文本；没有字幕时为 null。 */
    public String getSubtitleText() {
        return subtitleText;
    }

    /** 睡眠定时选项。 */
    public SleepTimerOption getSleepTimerOption() {
        return sleepTimerOption;
    }

    /** 睡眠定时剩余时间（毫秒）。 */
    public long getSleepTimerRemainingMs() {
        return sleepTimerRemainingMs;
    }

    /** 是否存在章节。 */
    public boolean hasChapters() {
        return hasChapters;
    }

    /** 当前章节下标；没有章节时为 -1。 */
    public int getCurrentChapterIndex() {
        return currentChapterIndex;
    }

    /** 队列长度。 */
    public int getQueueSize() {
        return queueSize;
    }

    /** 下载状态；没有下载记录时为 null。 */
    public DownloadState getDownloadState() {
        return downloadState;
    }

    /** 是否已下载完成。 */
    public boolean isDownloaded() {
        return downloadState == DownloadState.COMPLETED;
    }

    /** 是否有播放内容。 */
    public boolean hasContent() {
        return episodeId > 0L;
    }

    /** 是否缓冲中。 */
    public boolean isBuffering() {
        return status == PlaybackStatus.BUFFERING;
    }

    /** 空状态。 */
    public static PlayerUiState empty() {
        return new PlayerUiState(0L, null, null, null, false, 0L, 0L, 1.0f,
                PlaybackStatus.IDLE, null, false, false, null, SleepTimerOption.OFF, 0L,
                false, -1, 0, null);
    }
}
