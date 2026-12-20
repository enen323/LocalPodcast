package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 进度节流保存单测：播放期间至少每 5 秒落库一次。
 */
public class ProgressSaverTest {

    @Test
    public void firstRecordIsAlwaysDue() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(1_000L);
        ProgressSaver saver = new ProgressSaver(clock);

        assertTrue(saver.isDue());
    }

    @Test
    public void saveIsNotDueBeforeIntervalElapses() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(1_000L);
        ProgressSaver saver = new ProgressSaver(clock);
        saver.record(1_000L, 60_000L);
        saver.markSaved();

        clock.advance(4_999L);

        assertFalse(saver.isDue());
    }

    @Test
    public void saveIsDueAfterFiveSeconds() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(1_000L);
        ProgressSaver saver = new ProgressSaver(clock);
        saver.record(1_000L, 60_000L);
        saver.markSaved();

        clock.advance(5_000L);

        assertTrue(saver.isDue());
    }

    @Test
    public void recordedPositionAndDurationAreExposed() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        ProgressSaver saver = new ProgressSaver(clock);

        saver.record(12_345L, 60_000L);

        assertEquals(12_345L, saver.getPositionMs());
        assertEquals(60_000L, saver.getDurationMs());
        assertEquals(5_000L, saver.getIntervalMs());
    }

    @Test
    public void negativePositionIsClampedToZero() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        ProgressSaver saver = new ProgressSaver(clock);

        saver.record(-100L, -1L);

        assertEquals(0L, saver.getPositionMs());
        assertEquals(0L, saver.getDurationMs());
    }
}
