package com.localpodcast.core.playback;

/**
 * 生效中的播放增强设置：全局设置与每订阅覆盖合并后的结果。
 */
public final class EffectivePlaybackSettings {

    private final float speed;
    private final int skipIntroMs;
    private final int skipOutroMs;
    private final boolean skipSilence;
    private final int volumeBoostDb;
    private final int resumeAfterPauseMs;

    public EffectivePlaybackSettings(float speed, int skipIntroMs, int skipOutroMs,
                                     boolean skipSilence, int volumeBoostDb, int resumeAfterPauseMs) {
        this.speed = speed;
        this.skipIntroMs = skipIntroMs;
        this.skipOutroMs = skipOutroMs;
        this.skipSilence = skipSilence;
        this.volumeBoostDb = volumeBoostDb;
        this.resumeAfterPauseMs = resumeAfterPauseMs;
    }

    /** 生效倍速。 */
    public float getSpeed() {
        return speed;
    }

    /** 跳过片头时长（毫秒）。 */
    public int getSkipIntroMs() {
        return skipIntroMs;
    }

    /** 跳过片尾时长（毫秒）。 */
    public int getSkipOutroMs() {
        return skipOutroMs;
    }

    /** 是否跳过静音。 */
    public boolean isSkipSilence() {
        return skipSilence;
    }

    /** 音量增强增益（dB）。 */
    public int getVolumeBoostDb() {
        return volumeBoostDb;
    }

    /** 暂停后自动回退时长（毫秒）。 */
    public int getResumeAfterPauseMs() {
        return resumeAfterPauseMs;
    }

    /** 默认设置：倍速 1.0，其余关闭。 */
    public static EffectivePlaybackSettings defaults() {
        return new EffectivePlaybackSettings(1.0f, 0, 0, false, 0, 0);
    }
}
