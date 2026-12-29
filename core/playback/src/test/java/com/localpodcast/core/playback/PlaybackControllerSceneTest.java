package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 播放场景控制器单测：场景即时生效、优先级、睡前定时与重启恢复。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackControllerSceneTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private PlaybackFakes.FakeClock clock;
    private PlaybackFakes.FakeScheduler scheduler;
    private PlaybackFakes.FakeQueueRepository queueRepository;
    private PlaybackFakes.FakeProgressRepository progressRepository;
    private PlaybackFakes.FakeSettingsRepository settingsRepository;
    private PlaybackFakes.FakePlayerGateway gateway;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private PlaybackController controller;

    @Before
    public void setUp() {
        clock = new PlaybackFakes.FakeClock(1_000L);
        scheduler = new PlaybackFakes.FakeScheduler();
        queueRepository = new PlaybackFakes.FakeQueueRepository();
        progressRepository = new PlaybackFakes.FakeProgressRepository();
        settingsRepository = new PlaybackFakes.FakeSettingsRepository();
        gateway = new PlaybackFakes.FakePlayerGateway();
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        when(feedRepository.findPlaybackPreferences(1L))
                .thenReturn(PlaybackPreferences.followGlobal());
        when(episodeRepository.checkLocalMedia(anyLong())).thenReturn(LocalMediaCheck.none());
        controller = buildController();
        controller.attachPlayer(gateway);
    }

    private PlaybackController buildController() {
        return new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, clock, Runnable::run, Runnable::run,
                scheduler, url -> "");
    }

    private void registerEpisode(long id) {
        Episode episode = new Episode();
        episode.id = id;
        episode.feedId = 1L;
        episode.title = "第 " + id + " 期";
        episode.enclosureUrl = "https://example.com/" + id + ".mp3";
        episode.mimeType = "audio/mpeg";
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(id)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(id)).thenReturn(null);
    }

    @Test
    public void sceneAppliesPresetImmediatelyAndPersistsSelection() {
        registerEpisode(1L);
        controller.playNow(1L);

        controller.setPlaybackScene(PlaybackScene.WORKOUT);

        assertEquals(PlaybackScene.WORKOUT, controller.getPlaybackScene().getValue());
        assertEquals(PlaybackScene.WORKOUT, settingsRepository.getPlaybackScene());
        assertEquals(1.5f, gateway.speed(), 0.0001f);
        assertEquals(6, gateway.volumeBoostDb());
        assertTrue(gateway.skipSilence());
        EffectivePlaybackSettings settings = controller.getEffectiveSettings();
        assertEquals(30_000, settings.getSkipIntroMs());
        assertEquals(15_000, settings.getSkipOutroMs());
    }

    @Test
    public void feedOverrideStillWinsOverScenePreset() {
        registerEpisode(1L);
        when(feedRepository.findPlaybackPreferences(1L)).thenReturn(
                new PlaybackPreferences(2.0f, null, null, null, Integer.valueOf(0)));
        controller.playNow(1L);

        controller.setPlaybackScene(PlaybackScene.COMMUTE);

        assertEquals(2.0f, gateway.speed(), 0.0001f);
        assertEquals(0, gateway.volumeBoostDb());
        assertTrue(gateway.skipSilence());
        assertEquals(15_000, controller.getEffectiveSettings().getSkipIntroMs());
    }

    @Test
    public void closingSceneRestoresGlobalSettings() {
        PlaybackEnhancements global = new PlaybackEnhancements(0.75f, 3_000, 4_000, false, 3, 5_000);
        settingsRepository.setEnhancements(global);
        registerEpisode(1L);
        controller.playNow(1L);
        controller.setPlaybackScene(PlaybackScene.COMMUTE);
        assertEquals(1.25f, gateway.speed(), 0.0001f);
        assertEquals(15_000, controller.getEffectiveSettings().getSkipIntroMs());

        controller.setPlaybackScene(PlaybackScene.NONE);

        assertEquals(PlaybackScene.NONE, controller.getPlaybackScene().getValue());
        assertEquals(0.75f, gateway.speed(), 0.0001f);
        assertFalse(gateway.skipSilence());
        assertEquals(3, gateway.volumeBoostDb());
        assertEquals(3_000, controller.getEffectiveSettings().getSkipIntroMs());
        assertEquals(4_000, controller.getEffectiveSettings().getSkipOutroMs());
    }

    @Test
    public void bedsideSceneStartsSleepTimerAndLeavingCancelsIt() {
        registerEpisode(1L);
        controller.playNow(1L);

        controller.setPlaybackScene(PlaybackScene.BEDSIDE);

        assertEquals(SleepTimerOption.MINUTES_30, controller.getSleepTimerOption().getValue());
        assertEquals(30L * 60_000L, controller.getSleepTimerRemainingMs());

        controller.setPlaybackScene(PlaybackScene.WORKOUT);

        assertEquals(SleepTimerOption.OFF, controller.getSleepTimerOption().getValue());
        assertEquals(0L, controller.getSleepTimerRemainingMs());
        clock.advance(60L * 60_000L);
        scheduler.tick();
        assertTrue(gateway.isPlaying());
    }

    @Test
    public void leavingBedsideSceneKeepsUserChosenSleepTimer() {
        registerEpisode(1L);
        controller.playNow(1L);
        controller.setPlaybackScene(PlaybackScene.BEDSIDE);

        controller.setSleepTimer(SleepTimerOption.MINUTES_45);
        controller.setPlaybackScene(PlaybackScene.COMMUTE);

        assertEquals(SleepTimerOption.MINUTES_45, controller.getSleepTimerOption().getValue());
        assertEquals(45L * 60_000L, controller.getSleepTimerRemainingMs());
    }

    @Test
    public void persistedSceneIsRestoredWithoutRestartingSleepTimer() {
        settingsRepository.setEnhancements(
                new PlaybackEnhancements(0.75f, 0, 0, false, 0, 0));
        settingsRepository.setPlaybackScene(PlaybackScene.BEDSIDE);
        PlaybackController restarted = buildController();
        restarted.attachPlayer(gateway);

        assertEquals(PlaybackScene.BEDSIDE, restarted.getPlaybackScene().getValue());
        registerEpisode(1L);
        restarted.playNow(1L);

        assertEquals(1.0f, gateway.speed(), 0.0001f);
        assertEquals(PlaybackScene.BEDSIDE, restarted.getPlaybackScene().getValue());
        assertEquals(SleepTimerOption.OFF, restarted.getSleepTimerOption().getValue());
        assertEquals(0L, restarted.getSleepTimerRemainingMs());
    }
}
