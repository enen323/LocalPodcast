package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.PlaybackProgress;

import org.junit.Test;

/**
 * 完成判定与续播位置单测。
 */
public class PlaybackCompletionPolicyTest {

    @Test
    public void ninetyFivePercentIsCompleted() {
        assertTrue(PlaybackCompletionPolicy.isCompleted(95_000L, 100_000L));
    }

    @Test
    public void justBelowNinetyFivePercentIsNotCompleted() {
        // 时长足够长，剩余时间远大于 30 秒，只由 95% 比例决定。
        assertFalse(PlaybackCompletionPolicy.isCompleted(949_000L, 1_000_000L));
    }

    @Test
    public void thirtySecondsRemainingIsCompleted() {
        assertTrue(PlaybackCompletionPolicy.isCompleted(70_000L, 100_000L));
    }

    @Test
    public void moreThanThirtySecondsRemainingIsNotCompleted() {
        assertFalse(PlaybackCompletionPolicy.isCompleted(69_000L, 100_000L));
    }

    @Test
    public void unknownDurationIsNeverCompleted() {
        assertFalse(PlaybackCompletionPolicy.isCompleted(10_000L, 0L));
        assertFalse(PlaybackCompletionPolicy.isCompleted(10_000L, -1L));
    }

    @Test
    public void positionBeyondDurationIsCompleted() {
        assertTrue(PlaybackCompletionPolicy.isCompleted(120_000L, 100_000L));
    }

    @Test
    public void resumePositionUsesSavedProgress() {
        PlaybackProgress progress = new PlaybackProgress();
        progress.positionMs = 42_000L;

        assertEquals(42_000L, PlaybackCompletionPolicy.resumePositionMs(progress));
    }

    @Test
    public void completedEpisodeRestartsFromZero() {
        PlaybackProgress progress = new PlaybackProgress();
        progress.positionMs = 95_000L;
        progress.completed = true;

        assertEquals(0L, PlaybackCompletionPolicy.resumePositionMs(progress));
    }

    @Test
    public void missingProgressResumesFromZero() {
        assertEquals(0L, PlaybackCompletionPolicy.resumePositionMs(null));
    }
}
