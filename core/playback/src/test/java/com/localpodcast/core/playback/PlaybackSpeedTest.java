package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.PlaybackSpeed;

import org.junit.Test;

/**
 * 倍速档位单测：范围、归一化与标签。
 */
public class PlaybackSpeedTest {

    @Test
    public void requiredPresetsAreAvailable() {
        assertTrue(PlaybackSpeed.PRESETS.contains(0.5f));
        assertTrue(PlaybackSpeed.PRESETS.contains(0.75f));
        assertTrue(PlaybackSpeed.PRESETS.contains(1.0f));
        assertTrue(PlaybackSpeed.PRESETS.contains(1.25f));
        assertTrue(PlaybackSpeed.PRESETS.contains(1.5f));
        assertTrue(PlaybackSpeed.PRESETS.contains(2.0f));
        assertTrue(PlaybackSpeed.PRESETS.contains(3.0f));
    }

    @Test
    public void speedIsClampedToTheSupportedRange() {
        assertEquals(0.5f, PlaybackSpeed.normalize(0.1f), 0.0001f);
        assertEquals(3.0f, PlaybackSpeed.normalize(9.0f), 0.0001f);
    }

    @Test
    public void speedSnapsToTheNearestPreset() {
        assertEquals(1.25f, PlaybackSpeed.normalize(1.3f), 0.0001f);
        assertEquals(1.5f, PlaybackSpeed.normalize(1.4f), 0.0001f);
    }

    @Test
    public void invalidSpeedFallsBackToDefault() {
        assertEquals(1.0f, PlaybackSpeed.normalize(0f), 0.0001f);
        assertEquals(1.0f, PlaybackSpeed.normalize(-1f), 0.0001f);
        assertEquals(1.0f, PlaybackSpeed.normalize(Float.NaN), 0.0001f);
    }

    @Test
    public void presetDetectionWorks() {
        assertTrue(PlaybackSpeed.isPreset(1.25f));
        assertFalse(PlaybackSpeed.isPreset(1.3f));
    }

    @Test
    public void labelsAreHumanReadable() {
        assertEquals("1x", PlaybackSpeed.label(1.0f));
        assertEquals("1.25x", PlaybackSpeed.label(1.25f));
        assertEquals("3x", PlaybackSpeed.label(3.0f));
    }
}
