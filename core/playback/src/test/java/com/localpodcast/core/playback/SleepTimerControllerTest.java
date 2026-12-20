package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.SleepTimerOption;

import org.junit.Test;

/**
 * 睡眠定时单测：各时长、倒计时、到期与取消。
 */
public class SleepTimerControllerTest {

    @Test
    public void offIsNotActive() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        SleepTimerController controller = new SleepTimerController(clock);

        assertFalse(controller.isActive());
        assertEquals(SleepTimerOption.OFF, controller.getOption());
    }

    @Test
    public void eachPresetDurationIsSupported() {
        assertEquals(15L * 60_000L, SleepTimerOption.MINUTES_15.getDurationMs());
        assertEquals(30L * 60_000L, SleepTimerOption.MINUTES_30.getDurationMs());
        assertEquals(45L * 60_000L, SleepTimerOption.MINUTES_45.getDurationMs());
        assertEquals(60L * 60_000L, SleepTimerOption.MINUTES_60.getDurationMs());
    }

    @Test
    public void remainingTimeCountsDown() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        SleepTimerController controller = new SleepTimerController(clock);

        controller.start(SleepTimerOption.MINUTES_15);
        clock.advance(60_000L);

        assertTrue(controller.isActive());
        assertEquals(14L * 60_000L, controller.getRemainingMs());
    }

    @Test
    public void timerExpiresAtTheConfiguredMoment() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        SleepTimerController controller = new SleepTimerController(clock);

        controller.start(SleepTimerOption.MINUTES_15);
        clock.advance(15L * 60_000L);

        assertTrue(controller.isExpired());
        assertEquals(0L, controller.getRemainingMs());
    }

    @Test
    public void timerIsNotExpiredBeforeDeadline() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        SleepTimerController controller = new SleepTimerController(clock);

        controller.start(SleepTimerOption.MINUTES_30);
        clock.advance(29L * 60_000L);

        assertFalse(controller.isExpired());
    }

    @Test
    public void cancelClearsTheTimer() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        SleepTimerController controller = new SleepTimerController(clock);

        controller.start(SleepTimerOption.MINUTES_45);
        controller.cancel();

        assertFalse(controller.isActive());
        assertFalse(controller.isExpired());
        assertEquals(SleepTimerOption.OFF, controller.getOption());
    }

    @Test
    public void endOfEpisodeHasNoFixedRemainingTime() {
        PlaybackFakes.FakeClock clock = new PlaybackFakes.FakeClock(0L);
        SleepTimerController controller = new SleepTimerController(clock);

        controller.start(SleepTimerOption.END_OF_EPISODE);

        assertTrue(controller.isActive());
        assertTrue(controller.getOption().isEndOfEpisode());
        assertFalse(controller.isExpired());
        assertEquals(0L, controller.getRemainingMs());
    }

    @Test
    public void minutesAreResolvedToOptions() {
        assertEquals(SleepTimerOption.MINUTES_15, SleepTimerOption.fromMinutes(15));
        assertEquals(SleepTimerOption.OFF, SleepTimerOption.fromMinutes(7));
    }
}
