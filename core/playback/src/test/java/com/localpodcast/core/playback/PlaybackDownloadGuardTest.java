package com.localpodcast.core.playback;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 播放层的下载守卫单测（DL-11）：正在播放判定与本地文件删除后的安全切换。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackDownloadGuardTest {

    private PlaybackController controller;
    private PlaybackDownloadGuard guard;

    @Before
    public void setUp() {
        controller = mock(PlaybackController.class);
        guard = new PlaybackDownloadGuard(controller);
    }

    @Test
    public void currentlyPlayingEpisodeIsReported() {
        when(controller.getCurrentEpisodeId()).thenReturn(5L);

        assertTrue(guard.isCurrentlyPlaying(5L));
        assertFalse(guard.isCurrentlyPlaying(6L));
    }

    @Test
    public void invalidEpisodeIdIsNeverPlaying() {
        when(controller.getCurrentEpisodeId()).thenReturn(5L);

        assertFalse(guard.isCurrentlyPlaying(0L));
        assertFalse(guard.isCurrentlyPlaying(-1L));
    }

    @Test
    public void removingLocalFileReloadsTheCurrentEpisode() {
        when(controller.getCurrentEpisodeId()).thenReturn(5L);

        guard.onLocalFileRemoved(5L);

        verify(controller).reloadCurrentEpisode();
    }

    @Test
    public void removingLocalFileOfAnotherEpisodeDoesNotTouchPlayback() {
        when(controller.getCurrentEpisodeId()).thenReturn(5L);

        guard.onLocalFileRemoved(6L);

        verify(controller, never()).reloadCurrentEpisode();
    }
}
