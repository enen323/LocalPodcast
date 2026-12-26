package com.localpodcast.core.playback;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackSpeed;

/**
 * 播放增强解析：合并全局设置与每订阅覆盖。
 *
 * <p>每订阅覆盖优先于全局设置；覆盖项为 null（跟随全局）时使用全局值。
 */
public final class PlaybackEnhancementResolver {

    private PlaybackEnhancementResolver() {
    }

    /**
     * 合并全局设置与每订阅覆盖。
     *
     * @param global 全局播放增强设置，可为 null
     * @param prefs  每订阅覆盖，可为 null
     */
    public static EffectivePlaybackSettings resolve(PlaybackEnhancements global,
                                                    PlaybackPreferences prefs) {
        PlaybackEnhancements base = global == null ? PlaybackEnhancements.defaults() : global;
        if (prefs == null) {
            return fromGlobal(base);
        }
        float speed = prefs.getPlaybackSpeedOverride() == null
                ? base.getDefaultSpeed()
                : PlaybackSpeed.normalize(prefs.getPlaybackSpeedOverride());
        int skipIntro = prefs.getSkipIntroMs() == null
                ? base.getSkipIntroMs()
                : PlaybackEnhancements.clampSkipMs(prefs.getSkipIntroMs().intValue());
        int skipOutro = prefs.getSkipOutroMs() == null
                ? base.getSkipOutroMs()
                : PlaybackEnhancements.clampSkipMs(prefs.getSkipOutroMs().intValue());
        boolean skipSilence = prefs.getSkipSilenceOverride() == null
                ? base.isSkipSilence()
                : prefs.getSkipSilenceOverride();
        int volumeBoost = prefs.getVolumeBoostDbOverride() == null
                ? base.getVolumeBoostDb()
                : prefs.getVolumeBoostDbOverride();
        return new EffectivePlaybackSettings(speed, skipIntro, skipOutro, skipSilence,
                volumeBoost, base.getResumeAfterPauseMs());
    }

    /** 只使用全局设置。 */
    public static EffectivePlaybackSettings fromGlobal(PlaybackEnhancements global) {
        PlaybackEnhancements base = global == null ? PlaybackEnhancements.defaults() : global;
        return new EffectivePlaybackSettings(base.getDefaultSpeed(), base.getSkipIntroMs(),
                base.getSkipOutroMs(), base.isSkipSilence(), base.getVolumeBoostDb(),
                base.getResumeAfterPauseMs());
    }
}
