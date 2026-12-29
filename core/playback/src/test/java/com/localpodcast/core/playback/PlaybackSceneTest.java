package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.SleepTimerOption;

import org.junit.Test;

/**
 * 播放场景预设单测：三场景参数、睡前定时与持久化名称解析。
 */
public class PlaybackSceneTest {

    @Test
    public void commutePresetUsesConfiguredParameters() {
        PlaybackEnhancements preset = PlaybackScene.COMMUTE.getEnhancements();

        assertNotNull(preset);
        assertEquals(1.25f, preset.getDefaultSpeed(), 0.0001f);
        assertEquals(15_000, preset.getSkipIntroMs());
        assertEquals(10_000, preset.getSkipOutroMs());
        assertTrue(preset.isSkipSilence());
        assertEquals(3, preset.getVolumeBoostDb());
        assertEquals(5_000, preset.getResumeAfterPauseMs());
        assertEquals(SleepTimerOption.OFF, PlaybackScene.COMMUTE.getSleepTimerOnEnter());
    }

    @Test
    public void bedsidePresetStartsThirtyMinuteSleepTimer() {
        PlaybackEnhancements preset = PlaybackScene.BEDSIDE.getEnhancements();

        assertNotNull(preset);
        assertEquals(1.0f, preset.getDefaultSpeed(), 0.0001f);
        assertEquals(0, preset.getSkipIntroMs());
        assertEquals(0, preset.getSkipOutroMs());
        assertFalse(preset.isSkipSilence());
        assertEquals(0, preset.getVolumeBoostDb());
        assertEquals(SleepTimerOption.MINUTES_30,
                PlaybackScene.BEDSIDE.getSleepTimerOnEnter());
    }

    @Test
    public void workoutPresetUsesConfiguredParameters() {
        PlaybackEnhancements preset = PlaybackScene.WORKOUT.getEnhancements();

        assertNotNull(preset);
        assertEquals(1.5f, preset.getDefaultSpeed(), 0.0001f);
        assertEquals(30_000, preset.getSkipIntroMs());
        assertEquals(15_000, preset.getSkipOutroMs());
        assertTrue(preset.isSkipSilence());
        assertEquals(6, preset.getVolumeBoostDb());
        assertEquals(SleepTimerOption.OFF, PlaybackScene.WORKOUT.getSleepTimerOnEnter());
    }

    @Test
    public void noneSceneHasNoPresetAndIsInactive() {
        assertNull(PlaybackScene.NONE.getEnhancements());
        assertFalse(PlaybackScene.NONE.isActive());
        assertTrue(PlaybackScene.COMMUTE.isActive());
    }

    @Test
    public void unknownPersistedNameFallsBackToNone() {
        assertEquals(PlaybackScene.WORKOUT, PlaybackScene.fromName("WORKOUT"));
        assertEquals(PlaybackScene.NONE, PlaybackScene.fromName("UNKNOWN"));
        assertEquals(PlaybackScene.NONE, PlaybackScene.fromName(null));
        assertEquals(PlaybackScene.NONE, PlaybackScene.normalize(null));
    }
}
