package com.localpodcast.core.playback;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackSpeed;

/**
 * 播放增强解析：合并场景预设、全局设置与每订阅覆盖。
 *
 * <p>优先级：每订阅覆盖 > 场景预设 > 全局设置。场景关闭时直接使用全局设置；
 * 覆盖项为 null（跟随全局/场景）时使用下层值。
 */
public final class PlaybackEnhancementResolver {

    private PlaybackEnhancementResolver() {
    }

    /**
     * 合并全局设置与每订阅覆盖（无场景）。
     *
     * @param global 全局播放增强设置，可为 null
     * @param prefs  每订阅覆盖，可为 null
     */
    public static EffectivePlaybackSettings resolve(PlaybackEnhancements global,
                                                    PlaybackPreferences prefs) {
        return resolve(PlaybackScene.NONE, global, prefs);
    }

    /**
     * 合并场景预设、全局设置与每订阅覆盖。
     *
     * @param scene  当前场景；null 视为关闭
     * @param global 全局播放增强设置，可为 null
     * @param prefs  每订阅覆盖，可为 null
     */
    public static EffectivePlaybackSettings resolve(PlaybackScene scene,
                                                    PlaybackEnhancements global,
                                                    PlaybackPreferences prefs) {
        PlaybackScene normalized = PlaybackScene.normalize(scene);
        PlaybackEnhancements base = normalized.getEnhancements();
        if (base == null) {
            base = global == null ? PlaybackEnhancements.defaults() : global;
        }
        if (prefs == null) {
            return fromEnhancements(base);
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
        return fromEnhancements(base);
    }

    private static EffectivePlaybackSettings fromEnhancements(PlaybackEnhancements base) {
        return new EffectivePlaybackSettings(base.getDefaultSpeed(), base.getSkipIntroMs(),
                base.getSkipOutroMs(), base.isSkipSilence(), base.getVolumeBoostDb(),
                base.getResumeAfterPauseMs());
    }
}
