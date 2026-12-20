package com.localpodcast.core.model;

/**
 * 全局播放增强设置（不可变）。
 *
 * <p>包含默认倍速、跳过片头/片尾时长、跳过静音开关、音量增强增益与暂停后自动回退时长。
 * 每订阅可以通过 {@link PlaybackPreferences} 覆盖其中部分项。
 */
public final class PlaybackEnhancements {

    /** 跳过时长上限（秒）。 */
    public static final int MAX_SKIP_SECONDS = 120;

    /** 音量增强档位（dB）。 */
    public static final int[] VOLUME_BOOST_LEVELS = {0, 3, 6};

    /** 暂停后自动回退档位（秒）。 */
    public static final int[] RESUME_BACK_LEVELS = {0, 5, 10, 15, 30};

    private final float defaultSpeed;
    private final int skipIntroMs;
    private final int skipOutroMs;
    private final boolean skipSilence;
    private final int volumeBoostDb;
    private final int resumeAfterPauseMs;

    public PlaybackEnhancements(float defaultSpeed, int skipIntroMs, int skipOutroMs,
                                boolean skipSilence, int volumeBoostDb, int resumeAfterPauseMs) {
        this.defaultSpeed = PlaybackSpeed.normalize(defaultSpeed);
        this.skipIntroMs = clampSkipMs(skipIntroMs);
        this.skipOutroMs = clampSkipMs(skipOutroMs);
        this.skipSilence = skipSilence;
        this.volumeBoostDb = volumeBoostDb;
        this.resumeAfterPauseMs = resumeAfterPauseMs;
    }

    /** 默认倍速。 */
    public float getDefaultSpeed() {
        return defaultSpeed;
    }

    /** 跳过片头时长（毫秒，0–120s）。 */
    public int getSkipIntroMs() {
        return skipIntroMs;
    }

    /** 跳过片尾时长（毫秒，0–120s）。 */
    public int getSkipOutroMs() {
        return skipOutroMs;
    }

    /** 是否跳过静音。 */
    public boolean isSkipSilence() {
        return skipSilence;
    }

    /** 音量增强增益（dB，0 表示关闭）。 */
    public int getVolumeBoostDb() {
        return volumeBoostDb;
    }

    /** 暂停后自动回退时长（毫秒，0 表示关闭）。 */
    public int getResumeAfterPauseMs() {
        return resumeAfterPauseMs;
    }

    /** 默认设置：倍速 1.0，不跳过片头片尾，不跳过静音，无音量增强，不自动回退。 */
    public static PlaybackEnhancements defaults() {
        return new PlaybackEnhancements(PlaybackSpeed.DEFAULT, 0, 0, false, 0, 0);
    }

    /** 跳过时长截断到 [0, 120s]。 */
    public static int clampSkipMs(int skipMs) {
        if (skipMs <= 0) {
            return 0;
        }
        return Math.min(skipMs, MAX_SKIP_SECONDS * 1000);
    }
}
