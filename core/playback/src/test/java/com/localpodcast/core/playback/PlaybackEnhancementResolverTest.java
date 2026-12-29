package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;

import org.junit.Test;

/**
 * 播放增强解析单测：全局设置与每订阅覆盖的优先级、取值边界。
 */
public class PlaybackEnhancementResolverTest {

    @Test
    public void globalSettingsApplyWhenNoOverrideExists() {
        PlaybackEnhancements global = new PlaybackEnhancements(1.5f, 30_000, 60_000, true, 3, 10_000);

        EffectivePlaybackSettings settings =
                PlaybackEnhancementResolver.resolve(global, PlaybackPreferences.followGlobal());

        assertEquals(1.5f, settings.getSpeed(), 0.0001f);
        assertEquals(30_000, settings.getSkipIntroMs());
        assertEquals(60_000, settings.getSkipOutroMs());
        assertTrue(settings.isSkipSilence());
        assertEquals(3, settings.getVolumeBoostDb());
        assertEquals(10_000, settings.getResumeAfterPauseMs());
    }

    @Test
    public void feedOverrideWinsOverGlobalSetting() {
        PlaybackEnhancements global = new PlaybackEnhancements(1.0f, 0, 0, false, 0, 0);
        PlaybackPreferences overrides = new PlaybackPreferences(2.0f, 15_000L, 45_000L,
                Boolean.TRUE, Integer.valueOf(6));

        EffectivePlaybackSettings settings =
                PlaybackEnhancementResolver.resolve(global, overrides);

        assertEquals(2.0f, settings.getSpeed(), 0.0001f);
        assertEquals(15_000, settings.getSkipIntroMs());
        assertEquals(45_000, settings.getSkipOutroMs());
        assertTrue(settings.isSkipSilence());
        assertEquals(6, settings.getVolumeBoostDb());
    }

    @Test
    public void nullOverrideFallsBackToGlobalValue() {
        PlaybackEnhancements global = new PlaybackEnhancements(1.25f, 10_000, 20_000, false, 3, 0);
        PlaybackPreferences overrides = new PlaybackPreferences(null, null, null, null, null);

        EffectivePlaybackSettings settings =
                PlaybackEnhancementResolver.resolve(global, overrides);

        assertEquals(1.25f, settings.getSpeed(), 0.0001f);
        assertEquals(10_000, settings.getSkipIntroMs());
        assertEquals(20_000, settings.getSkipOutroMs());
        assertFalse(settings.isSkipSilence());
        assertEquals(3, settings.getVolumeBoostDb());
    }

    @Test
    public void missingPreferencesUseGlobalSettings() {
        PlaybackEnhancements global = new PlaybackEnhancements(1.0f, 12_000, 0, false, 0, 0);

        EffectivePlaybackSettings settings = PlaybackEnhancementResolver.resolve(global, null);

        assertEquals(12_000, settings.getSkipIntroMs());
    }

    @Test
    public void skipDurationsAreClampedToTheAllowedRange() {
        PlaybackEnhancements tooLarge = new PlaybackEnhancements(1.0f, 500_000, 500_000, false, 0, 0);

        assertEquals(120_000, tooLarge.getSkipIntroMs());
        assertEquals(120_000, tooLarge.getSkipOutroMs());
    }

    @Test
    public void zeroSkipDurationIsAllowed() {
        PlaybackEnhancements zero = new PlaybackEnhancements(1.0f, 0, 0, false, 0, 0);

        assertEquals(0, zero.getSkipIntroMs());
        assertEquals(0, zero.getSkipOutroMs());
    }

    @Test
    public void negativeSkipDurationIsClampedToZero() {
        PlaybackEnhancements negative = new PlaybackEnhancements(1.0f, -5_000, -1, false, 0, 0);

        assertEquals(0, negative.getSkipIntroMs());
        assertEquals(0, negative.getSkipOutroMs());
    }

    @Test
    public void speedIsNormalisedToASupportedPreset() {
        PlaybackEnhancements global = new PlaybackEnhancements(9.9f, 0, 0, false, 0, 0);

        assertEquals(3.0f, global.getDefaultSpeed(), 0.0001f);
    }
    @Test
    public void scenePresetOverridesGlobalWithoutFeedOverrides() {
        PlaybackEnhancements global = new PlaybackEnhancements(1.0f, 0, 0, false, 0, 0);

        EffectivePlaybackSettings settings = PlaybackEnhancementResolver.resolve(
                PlaybackScene.WORKOUT, global, PlaybackPreferences.followGlobal());

        assertEquals(1.5f, settings.getSpeed(), 0.0001f);
        assertEquals(30_000, settings.getSkipIntroMs());
        assertEquals(15_000, settings.getSkipOutroMs());
        assertTrue(settings.isSkipSilence());
        assertEquals(6, settings.getVolumeBoostDb());
        assertEquals(0, settings.getResumeAfterPauseMs());
    }

    @Test
    public void feedOverrideWinsOverScenePreset() {
        PlaybackEnhancements global = new PlaybackEnhancements(1.0f, 0, 0, false, 0, 0);
        PlaybackPreferences overrides = new PlaybackPreferences(2.0f, null, 45_000L,
                null, Integer.valueOf(0));

        EffectivePlaybackSettings settings = PlaybackEnhancementResolver.resolve(
                PlaybackScene.COMMUTE, global, overrides);

        assertEquals(2.0f, settings.getSpeed(), 0.0001f);
        assertEquals(15_000, settings.getSkipIntroMs());
        assertEquals(45_000, settings.getSkipOutroMs());
        assertTrue(settings.isSkipSilence());
        assertEquals(0, settings.getVolumeBoostDb());
        assertEquals(5_000, settings.getResumeAfterPauseMs());
    }

    @Test
    public void closingSceneFallsBackToGlobalSettings() {
        PlaybackEnhancements global = new PlaybackEnhancements(0.75f, 3_000, 4_000, false, 3, 5_000);

        EffectivePlaybackSettings settings = PlaybackEnhancementResolver.resolve(
                PlaybackScene.NONE, global, PlaybackPreferences.followGlobal());

        assertEquals(0.75f, settings.getSpeed(), 0.0001f);
        assertEquals(3_000, settings.getSkipIntroMs());
        assertEquals(4_000, settings.getSkipOutroMs());
        assertFalse(settings.isSkipSilence());
        assertEquals(3, settings.getVolumeBoostDb());
    }

}
