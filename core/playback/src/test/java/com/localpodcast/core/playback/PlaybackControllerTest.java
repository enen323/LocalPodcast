package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.Chapter;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.PlaybackStatus;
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
 * 播放核心控制器单测。
 *
 * <p>覆盖播放控制、队列、倍速、字幕、章节、睡眠定时、进度落库、完成判定、
 * 错误恢复与播放增强。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackControllerTest {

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
    private String fetchedText;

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
        when(feedRepository.findPlaybackPreferences(1L)).thenReturn(PlaybackPreferences.followGlobal());
        when(episodeRepository.checkLocalMedia(anyLong())).thenReturn(LocalMediaCheck.none());
        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, clock, Runnable::run, Runnable::run,
                scheduler, this::fetch);
        controller.attachPlayer(gateway);
    }

    private String fetch(String url) {
        return fetchedText;
    }

    // ------------------------------------------------------------ 播放控制

    @Test
    public void playNowReplacesTheQueueAndStartsPlayback() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");

        controller.playNow(1L);

        assertEquals(1, queueRepository.episodeIds().size());
        assertEquals(Long.valueOf(1L), queueRepository.episodeIds().get(0));
        assertEquals(1L, gateway.preparedEpisodeId());
        assertEquals("https://example.com/a.mp3", gateway.preparedUri());
        assertEquals("audio/mpeg", gateway.preparedMimeType());
        assertTrue(gateway.isPlaying());
    }

    @Test
    public void downloadedFileIsPreferredOverNetworkStream() throws Exception {
        java.io.File local = java.io.File.createTempFile("local", ".mp3");
        local.deleteOnExit();
        String path = local.getAbsolutePath();
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        when(episodeRepository.findLocalFilePath(1L)).thenReturn(path);
        when(episodeRepository.checkLocalMedia(1L))
                .thenReturn(LocalMediaCheck.available(path));

        controller.playNow(1L);

        assertEquals(path, gateway.preparedUri());
    }

    @Test
    public void hlsStreamUsesTheHlsMimeType() {
        registerEpisode(1L, "https://example.com/live.m3u8", null);

        controller.playNow(1L);

        assertEquals("application/x-mpegURL", gateway.preparedMimeType());
    }

    @Test
    public void videoEpisodeShowsAnUnsupportedMessageInsteadOfPlaying() {
        Episode episode = new Episode();
        episode.id = 2L;
        episode.feedId = 1L;
        episode.mediaKind = MediaKind.VIDEO;
        episode.enclosureUrl = "https://example.com/v.mp4";
        episode.mimeType = "video/mp4";
        when(episodeRepository.findEpisodeById(2L)).thenReturn(episode);

        controller.playNow(2L);

        PlaybackState state = controller.getState().getValue();
        assertNotNull(state.getError());
        assertTrue(state.getError().getMessage().contains("视频"));
        assertEquals(0, gateway.prepareCount());
    }

    @Test
    public void toggleSwitchesBetweenPlayAndPause() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        assertTrue(controller.getState().getValue().isPlaying());

        controller.togglePlayPause();

        assertFalse(controller.getState().getValue().isPlaying());
        assertTrue(gateway.pauseCount() > 0);
    }

    @Test
    public void stateReportsBufferingWhilePreparing() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");

        controller.playNow(1L);

        assertEquals(PlaybackStatus.BUFFERING, controller.getState().getValue().getStatus());
    }

    @Test
    public void stateBecomesReadyWhenThePlayerIsReady() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        gateway.emitState(PlayerGateway.STATE_READY);

        assertEquals(PlaybackStatus.READY, controller.getState().getValue().getStatus());
    }

    // ------------------------------------------------------------ 队列

    @Test
    public void enqueueAppendsToTheEndOfTheQueue() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.enqueue(2L);

        assertEquals(2, queueRepository.episodeIds().size());
        assertEquals(Long.valueOf(2L), queueRepository.episodeIds().get(1));
    }

    @Test
    public void playNextInsertsAfterTheCurrentItem() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        registerEpisode(3L, "https://example.com/c.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(3L);

        controller.playNext(2L);

        assertEquals(Long.valueOf(2L), queueRepository.episodeIds().get(1));
        assertEquals(Long.valueOf(3L), queueRepository.episodeIds().get(2));
    }

    @Test
    public void removingTheCurrentItemPlaysTheNextOne() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(2L);

        controller.removeFromQueue(1L);

        assertEquals(2L, gateway.preparedEpisodeId());
    }

    @Test
    public void removingTheLastItemStopsPlayback() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.removeFromQueue(1L);

        assertTrue(gateway.stopCount() > 0);
        assertEquals(0L, controller.getCurrentEpisodeId());
    }

    @Test
    public void clearingTheQueueStopsPlayback() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.clearQueue();

        assertEquals(0, queueRepository.episodeIds().size());
        assertEquals(0L, controller.getCurrentEpisodeId());
    }

    @Test
    public void reorderingTheQueueKeepsEveryItem() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        registerEpisode(3L, "https://example.com/c.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(2L);
        controller.enqueue(3L);

        controller.moveInQueue(0, 2);

        assertEquals(Long.valueOf(2L), queueRepository.episodeIds().get(0));
        assertEquals(Long.valueOf(3L), queueRepository.episodeIds().get(1));
        assertEquals(Long.valueOf(1L), queueRepository.episodeIds().get(2));
    }

    // ------------------------------------------------------------ 倍速

    @Test
    public void speedChangeAppliesImmediatelyWithoutInterruptingPlayback() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.setSpeed(1.5f);

        assertEquals(1.5f, gateway.speed(), 0.0001f);
        assertTrue(gateway.isPlaying());
        assertEquals(1.5f, controller.getState().getValue().getSpeed(), 0.0001f);
    }

    @Test
    public void speedChangeIsPersistedAsTheDefaultSpeed() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.setSpeed(2.0f);

        assertEquals(2.0f, settingsRepository.getDefaultSpeed(), 0.0001f);
    }

    // ------------------------------------------------------------ 进度与完成

    @Test
    public void pausingSavesProgressImmediately() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        gateway.setDurationMs(60_000L);
        gateway.setPositionMs(12_000L);

        controller.pausePlayback();

        assertNotNull(progressRepository.findProgress(1L));
        assertEquals(12_000L, progressRepository.findProgress(1L).positionMs);
    }

    @Test
    public void seekingSavesProgressImmediately() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        gateway.setDurationMs(60_000L);

        controller.seekTo(30_000L);

        assertEquals(30_000L, progressRepository.findProgress(1L).positionMs);
    }

    @Test
    public void progressIsSavedAtMostEveryFiveSecondsWhilePlaying() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        gateway.setDurationMs(60_000L);
        gateway.setPositionMs(1_000L);

        scheduler.tick();
        int afterFirst = progressRepository.saveCount();

        scheduler.tick();
        assertEquals(afterFirst, progressRepository.saveCount());

        clock.advance(5_000L);
        scheduler.tick();
        assertEquals(afterFirst + 1, progressRepository.saveCount());
    }

    @Test
    public void reachingNinetyFivePercentMarksTheEpisodeCompleted() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        gateway.setDurationMs(100_000L);
        gateway.setPositionMs(95_500L);

        scheduler.tick();

        assertTrue(progressRepository.findProgress(1L).completed);
    }

    @Test
    public void thirtySecondsRemainingMarksTheEpisodeCompleted() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        gateway.setDurationMs(100_000L);
        gateway.setPositionMs(70_000L);

        scheduler.tick();

        assertTrue(progressRepository.findProgress(1L).completed);
    }

    @Test
    public void completedEpisodeRestartsFromZero() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        progressRepository.put(1L, 95_000L, 100_000L, true);

        controller.playNow(1L);

        assertEquals(0L, gateway.getPositionMs());
    }

    @Test
    public void unfinishedEpisodeResumesFromTheSavedPosition() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        progressRepository.put(1L, 42_000L, 100_000L, false);

        controller.playNow(1L);

        assertEquals(42_000L, gateway.getPositionMs());
    }

    // ------------------------------------------------------------ 睡眠定时

    @Test
    public void sleepTimerPausesPlaybackWhenItExpires() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.setSleepTimer(SleepTimerOption.MINUTES_15);
        clock.advance(15L * 60_000L);

        scheduler.tick();

        assertFalse(gateway.isPlaying());
        assertTrue(gateway.pauseCount() > 0);
        assertEquals(0, gateway.stopCount());
        assertEquals(SleepTimerOption.OFF, controller.getSleepTimerOption().getValue());
    }

    @Test
    public void cancellingTheSleepTimerKeepsPlaybackRunning() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.setSleepTimer(SleepTimerOption.MINUTES_30);

        controller.cancelSleepTimer();
        clock.advance(60L * 60_000L);
        scheduler.tick();

        assertTrue(gateway.isPlaying());
        assertEquals(SleepTimerOption.OFF, controller.getSleepTimerOption().getValue());
    }

    @Test
    public void endOfEpisodeTimerDoesNotAdvanceToTheNextItem() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(2L);
        controller.setSleepTimer(SleepTimerOption.END_OF_EPISODE);

        gateway.emitEnded();

        assertEquals(1L, gateway.preparedEpisodeId());
        assertEquals(SleepTimerOption.OFF, controller.getSleepTimerOption().getValue());
    }

    @Test
    public void remainingTimeIsExposedForTheCountdown() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.setSleepTimer(SleepTimerOption.MINUTES_45);

        clock.advance(60_000L);

        assertEquals(44L * 60_000L, controller.getSleepTimerRemainingMs());
    }

    // ------------------------------------------------------------ 跳过片尾

    @Test
    public void skippingTheOutroPlaysTheNextQueueItem() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        settingsRepository.setEnhancements(new PlaybackEnhancements(1.0f, 0, 30_000, false, 0, 0));
        controller.playNow(1L);
        controller.enqueue(2L);
        gateway.setDurationMs(600_000L);
        gateway.setPositionMs(571_000L);

        scheduler.tick();

        assertEquals(2L, gateway.preparedEpisodeId());
    }

    @Test
    public void skippingTheOutroWithoutNextItemStopsPlaybackAndKeepsProgress() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        settingsRepository.setEnhancements(new PlaybackEnhancements(1.0f, 0, 30_000, false, 0, 0));
        controller.playNow(1L);
        gateway.setDurationMs(600_000L);
        gateway.setPositionMs(571_000L);

        scheduler.tick();

        assertTrue(gateway.stopCount() > 0);
        assertNotNull(progressRepository.findProgress(1L));
    }

    // ------------------------------------------------------------ 字幕与章节

    @Test
    public void transcriptIsParsedAndShownForTheCurrentPosition() {
        Episode episode = new Episode();
        episode.id = 1L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/a.mp3";
        episode.mimeType = "audio/mpeg";
        episode.transcriptUrl = "https://example.com/a.vtt";
        episode.transcriptType = "text/vtt";
        when(episodeRepository.findEpisodeById(1L)).thenReturn(episode);
        fetchedText = "WEBVTT\n\n00:00:00.000 --> 00:00:05.000\n你好\n";

        controller.playNow(1L);
        controller.setSubtitlesEnabled(true);

        gateway.setPositionMs(1_000L);
        scheduler.tick();

        assertEquals("你好", controller.getSubtitleText().getValue());
    }

    @Test
    public void subtitlesCanBeTurnedOffAgain() {
        Episode episode = new Episode();
        episode.id = 1L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/a.mp3";
        episode.mimeType = "audio/mpeg";
        episode.transcriptUrl = "https://example.com/a.vtt";
        when(episodeRepository.findEpisodeById(1L)).thenReturn(episode);
        fetchedText = "WEBVTT\n\n00:00:00.000 --> 00:00:05.000\n你好\n";
        controller.playNow(1L);
        controller.setSubtitlesEnabled(true);

        controller.setSubtitlesEnabled(false);

        assertNull(controller.getSubtitleText().getValue());
    }

    @Test
    public void episodeWithoutTranscriptHasNoSubtitles() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");

        controller.playNow(1L);

        assertFalse(controller.hasSubtitles());
    }

    @Test
    public void localSubtitleFileReplacesTheTranscript() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.applyLocalSubtitle("1\n00:00:01,000 --> 00:00:03,000\n本地字幕\n",
                com.localpodcast.core.parser.subtitle.SubtitleFormat.SRT);
        controller.setSubtitlesEnabled(true);
        gateway.setPositionMs(2_000L);
        scheduler.tick();

        assertEquals("本地字幕", controller.getSubtitleText().getValue());
    }

    @Test
    public void chaptersAreParsedAndTheCurrentOneIsHighlighted() {
        Episode episode = new Episode();
        episode.id = 1L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/a.mp3";
        episode.mimeType = "audio/mpeg";
        episode.chaptersUrl = "https://example.com/chapters.json";
        when(episodeRepository.findEpisodeById(1L)).thenReturn(episode);
        fetchedText = "{\"chapters\":[{\"startTime\":0,\"title\":\"开场\"},"
                + "{\"startTime\":60,\"title\":\"正题\"}]}";

        controller.playNow(1L);
        gateway.setPositionMs(65_000L);

        assertEquals(2, controller.getChapters().getValue().size());
        Chapter chapter = controller.currentChapter(65_000L);
        assertNotNull(chapter);
        assertEquals("正题", chapter.getTitle());
        assertEquals(1, controller.getCurrentChapterIndex());
    }

    @Test
    public void invalidChaptersJsonKeepsTheEntryHidden() {
        Episode episode = new Episode();
        episode.id = 1L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/a.mp3";
        episode.mimeType = "audio/mpeg";
        episode.chaptersUrl = "https://example.com/chapters.json";
        when(episodeRepository.findEpisodeById(1L)).thenReturn(episode);
        fetchedText = "not-json";

        controller.playNow(1L);

        assertTrue(controller.getChapters().getValue().isEmpty());
        assertFalse(controller.hasChapters().getValue());
    }

    // ------------------------------------------------------------ 错误恢复

    @Test
    public void mediaErrorIsPublishedWithAReadableReason() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        gateway.emitError(new PlaybackError(PlaybackError.Kind.NOT_FOUND, "音频地址已失效", true));

        PlaybackState state = controller.getState().getValue();
        assertNotNull(state.getError());
        assertEquals(PlaybackError.Kind.NOT_FOUND, state.getError().getKind());
    }

    @Test
    public void retryReloadsTheMediaWithoutBreakingTheQueue() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);
        gateway.emitError(new PlaybackError(PlaybackError.Kind.NETWORK, "网络错误", true));

        controller.retry();

        assertEquals(2, gateway.prepareCount());
        assertEquals(1, queueRepository.episodeIds().size());
        assertNull(controller.getState().getValue().getError());
    }

    @Test
    public void errorDoesNotPreventSwitchingToTheNextItem() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(2L);
        gateway.emitError(new PlaybackError(PlaybackError.Kind.DECODE, "无法解码", true));

        controller.playNextInQueue();

        assertEquals(2L, gateway.preparedEpisodeId());
    }

    // ------------------------------------------------------------ 播放增强

    @Test
    public void globalEnhancementsApplyToTheCurrentPlaybackImmediately() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.updateGlobalEnhancements(
                new PlaybackEnhancements(1.5f, 0, 0, true, 6, 10_000));

        assertEquals(1.5f, gateway.speed(), 0.0001f);
        assertTrue(gateway.skipSilence());
        assertEquals(6, gateway.volumeBoostDb());
        assertEquals(1.5f, settingsRepository.getDefaultSpeed(), 0.0001f);
    }

    @Test
    public void feedOverrideWinsOverTheGlobalSpeed() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        settingsRepository.setEnhancements(new PlaybackEnhancements(1.0f, 0, 0, false, 0, 0));
        when(feedRepository.findPlaybackPreferences(1L))
                .thenReturn(new PlaybackPreferences(2.0f, null, null, null, null));
        controller.playNow(1L);

        assertEquals(2.0f, gateway.speed(), 0.0001f);
    }

    @Test
    public void feedPreferenceChangeAppliesToTheRunningPlayback() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.updateFeedPreferences(1L,
                new PlaybackPreferences(3.0f, null, null, null, null));

        assertEquals(3.0f, gateway.speed(), 0.0001f);
    }

    @Test
    public void pauseAfterResumeBackRewindsThePlayback() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        settingsRepository.setEnhancements(new PlaybackEnhancements(1.0f, 0, 0, false, 0, 10_000));
        controller.playNow(1L);
        gateway.setDurationMs(60_000L);
        gateway.setPositionMs(30_000L);

        controller.pausePlayback();
        controller.resumePlayback();

        assertEquals(20_000L, gateway.getPositionMs());
    }

    @Test
    public void skipIntroMovesTheStartPositionForward() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        settingsRepository.setEnhancements(new PlaybackEnhancements(1.0f, 15_000, 0, false, 0, 0));

        controller.playNow(1L);

        assertEquals(15_000L, gateway.getPositionMs());
    }

    // ------------------------------------------------------------ 会话恢复

    @Test
    public void sessionIsRestoredWithTheSavedPositionAfterProcessRestart() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        progressRepository.put(1L, 30_000L, 60_000L, false);
        queueRepository.replaceQueue(1L);

        PlaybackController restored = new PlaybackController(queueRepository, progressRepository,
                settingsRepository, episodeRepository, feedRepository, clock, Runnable::run,
                Runnable::run, scheduler, this::fetch);
        restored.attachPlayer(gateway);
        restored.restoreSession();

        assertEquals(1L, gateway.preparedEpisodeId());
        assertEquals(30_000L, gateway.getPositionMs());
        assertFalse(gateway.isPlaying());
    }

    @Test
    public void explicitPlaybackRequestIsNotOverwrittenBySessionRestore() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        progressRepository.put(2L, 30_000L, 60_000L, false);
        registerEpisode(2L, "https://example.com/b.mp3", "audio/mpeg");

        controller.playNow(1L);
        controller.restoreSession();

        assertEquals(1L, gateway.preparedEpisodeId());
    }

    @Test
    public void playbackServiceIsStartedWhenNoPlayerIsAttachedYet() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        final boolean[] started = new boolean[1];
        PlaybackController detached = new PlaybackController(queueRepository, progressRepository,
                settingsRepository, episodeRepository, feedRepository, clock, Runnable::run,
                Runnable::run, scheduler, this::fetch, () -> started[0] = true);

        detached.playNow(1L);

        assertTrue(started[0]);
        assertEquals(0, gateway.prepareCount());
    }

    @Test
    public void pendingPlaybackContinuesOnceThePlayerIsAttached() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        PlaybackController detached = new PlaybackController(queueRepository, progressRepository,
                settingsRepository, episodeRepository, feedRepository, clock, Runnable::run,
                Runnable::run, scheduler, this::fetch, () -> { });

        detached.playNow(1L);
        detached.attachPlayer(gateway);

        assertEquals(1L, gateway.preparedEpisodeId());
        assertTrue(gateway.isPlaying());
    }

    // ------------------------------------------------------------ 辅助

    private void registerEpisode(long episodeId, String url, String mimeType) {
        Episode episode = new Episode();
        episode.id = episodeId;
        episode.feedId = 1L;
        episode.title = "第 " + episodeId + " 期";
        episode.enclosureUrl = url;
        episode.mimeType = mimeType;
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(episodeId)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(episodeId)).thenReturn(null);
        Feed feed = new Feed();
        feed.id = 1L;
        feed.title = "示例订阅";
        when(feedRepository.findFeedById(1L)).thenReturn(feed);
    }
}
