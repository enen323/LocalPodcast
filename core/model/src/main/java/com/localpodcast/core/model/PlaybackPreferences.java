package com.localpodcast.core.model;

import java.util.Objects;

/**
 * 每订阅播放偏好覆盖（不可变）。
 *
 * <p>字段为 null 表示“跟随全局设置”。
 */
public final class PlaybackPreferences {

    private final Float playbackSpeedOverride;
    private final Long skipIntroMs;
    private final Long skipOutroMs;
    private final Boolean skipSilenceOverride;
    private final Integer volumeBoostDbOverride;

    public PlaybackPreferences(Float playbackSpeedOverride, Long skipIntroMs, Long skipOutroMs,
                               Boolean skipSilenceOverride, Integer volumeBoostDbOverride) {
        this.playbackSpeedOverride = playbackSpeedOverride;
        this.skipIntroMs = skipIntroMs;
        this.skipOutroMs = skipOutroMs;
        this.skipSilenceOverride = skipSilenceOverride;
        this.volumeBoostDbOverride = volumeBoostDbOverride;
    }

    /** 全部跟随全局。 */
    public static PlaybackPreferences followGlobal() {
        return new PlaybackPreferences(null, null, null, null, null);
    }

    /** 每订阅倍速覆盖，null 表示跟随全局。 */
    public Float getPlaybackSpeedOverride() {
        return playbackSpeedOverride;
    }

    /** 每订阅跳过片头时长（毫秒），null 表示跟随全局。 */
    public Long getSkipIntroMs() {
        return skipIntroMs;
    }

    /** 每订阅跳过片尾时长（毫秒），null 表示跟随全局。 */
    public Long getSkipOutroMs() {
        return skipOutroMs;
    }

    /** 每订阅跳过静音覆盖，null 表示跟随全局。 */
    public Boolean getSkipSilenceOverride() {
        return skipSilenceOverride;
    }

    /** 每订阅音量增强档位（dB），null 表示跟随全局。 */
    public Integer getVolumeBoostDbOverride() {
        return volumeBoostDbOverride;
    }

    /** 是否存在任何覆盖项。 */
    public boolean hasOverride() {
        return playbackSpeedOverride != null || skipIntroMs != null || skipOutroMs != null
                || skipSilenceOverride != null || volumeBoostDbOverride != null;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PlaybackPreferences)) {
            return false;
        }
        PlaybackPreferences that = (PlaybackPreferences) other;
        return Objects.equals(playbackSpeedOverride, that.playbackSpeedOverride)
                && Objects.equals(skipIntroMs, that.skipIntroMs)
                && Objects.equals(skipOutroMs, that.skipOutroMs)
                && Objects.equals(skipSilenceOverride, that.skipSilenceOverride)
                && Objects.equals(volumeBoostDbOverride, that.volumeBoostDbOverride);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playbackSpeedOverride, skipIntroMs, skipOutroMs,
                skipSilenceOverride, volumeBoostDbOverride);
    }
}
