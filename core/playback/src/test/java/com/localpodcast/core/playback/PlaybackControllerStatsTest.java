package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.common.time.SystemLocalTimeProvider;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 播放核心与收听统计的联动单测：播放时长的口径、剧集切换与重建场景。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackControllerStatsTest {

    /** 固定时区（UTC+8）。 */
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 2026-12-20 12:00:00（UTC+8）。 */
    private static final long NOON = LocalDateTime.of(2026, 12, 20, 12, 0, 0)
            .atZone(ZONE).toInstant().toEpochMilli();

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private PlaybackFakes.FakeClock clock;
    private PlaybackFakes.FakeScheduler scheduler;
    private PlaybackFakes.FakeQueueRepository queueRepository;
    private PlaybackFakes.FakeProgressRepository progressRepository;
    private PlaybackFakes.FakeSettingsRepository settingsRepository;
    private PlaybackFakes.FakePlayerGateway gateway;
    private PlaybackFakes.FakeStatsRepository statsRepository;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private PlaybackController controller;

    @Before
    public void setUp() {
        clock = new PlaybackFakes.FakeClock(NOON);
        scheduler = new PlaybackFakes.FakeScheduler();
        queueRepository = new PlaybackFakes.FakeQueueRepository();
        progressRepository = new PlaybackFakes.FakeProgressRepository();
        settingsRepository = new PlaybackFakes.FakeSettingsRepository();
        gateway = new PlaybackFakes.FakePlayerGateway();
        statsRepository = new PlaybackFakes.FakeStatsRepository();
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        when(episodeRepository.checkLocalMedia(anyLong())).thenReturn(LocalMediaCheck.none());
        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, clock, Runnable::run, Runnable::run,
                scheduler, url -> null, null, null, statsRepository,
                new SystemLocalTimeProvider(ZONE, clock));
        controller.attachPlayer(gateway);
    }

    @Test
    public void playingForSixtySecondsRecordsSixtySeconds() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);

        advance(60_000L, 60);
        controller.pausePlayback();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(60_000L, statsRepository.lastRecord().session.listenedMs);
        assertEquals(60_000L, statsRepository.dailyTotal());
        assertEquals(1L, statsRepository.lastRecord().session.episodeId);
    }

    @Test
    public void pausedTimeIsNotCounted() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        controller.pausePlayback();
        advance(30_000L, 30);

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.lastRecord().session.listenedMs);
        assertEquals(10_000L, statsRepository.dailyTotal());
    }

    @Test
    public void bufferingTimeIsNotCounted() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        gateway.emitState(PlayerGateway.STATE_BUFFERING);
        advance(30_000L, 30);
        controller.pausePlayback();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.lastRecord().session.listenedMs);
        assertEquals(10_000L, statsRepository.dailyTotal());
    }

    @Test
    public void doubleSpeedIsNotCompensated() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.setSpeed(2.0f);
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);

        advance(60_000L, 60);
        controller.pausePlayback();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(60_000L, statsRepository.lastRecord().session.listenedMs);
        assertEquals(60_000L, statsRepository.dailyTotal());
    }

    @Test
    public void switchingEpisodesRecordsSeparateSessions() {
        registerEpisode(1L, "https://example.com/a.mp3");
        registerEpisode(2L, "https://example.com/b.mp3");

        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        controller.playNow(2L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(5_000L, 5);
        controller.pausePlayback();

        assertEquals(2, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.listenedFor(1L));
        assertEquals(5_000L, statsRepository.listenedFor(2L));
        assertEquals(15_000L, statsRepository.dailyTotal());
    }

    @Test
    public void destroyingTheServiceFlushesTheSession() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        controller.detachPlayer();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.lastRecord().session.listenedMs);
        assertEquals(10_000L, statsRepository.dailyTotal());
    }

    @Test
    public void recreatingTheScreenDoesNotSplitOrDuplicateTheSession() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        // 界面重建后重新连接同一个播放器：会话继续，不会重复计时。
        controller.attachPlayer(gateway);
        advance(10_000L, 10);
        controller.pausePlayback();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(20_000L, statsRepository.lastRecord().session.listenedMs);
        assertEquals(20_000L, statsRepository.dailyTotal());
    }

    @Test
    public void reconnectingTheServiceDoesNotCountTheSameTimeTwice() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        // 服务销毁后重建：旧会话落库，新会话从零开始。
        controller.detachPlayer();
        controller.attachPlayer(gateway);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);
        controller.pausePlayback();

        assertEquals(2, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.listenedFor(1L));
        assertEquals(20_000L, statsRepository.dailyTotal());
    }

    @Test
    public void seekingFlushesTheCurrentSession() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        controller.seekTo(30_000L);

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.lastRecord().session.listenedMs);
    }

    @Test
    public void stoppingFlushesTheCurrentSession() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        advance(10_000L, 10);

        controller.stopPlayback();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(10_000L, statsRepository.lastRecord().session.listenedMs);
    }

    @Test
    public void maximumPositionIsRecordedWithTheSession() {
        registerEpisode(1L, "https://example.com/a.mp3");
        controller.playNow(1L);
        gateway.emitState(PlayerGateway.STATE_READY);
        gateway.setDurationMs(120_000L);
        advance(10_000L, 10);
        gateway.setPositionMs(95_000L);
        scheduler.tick();

        controller.pausePlayback();

        assertEquals(1, statsRepository.sessionCount());
        assertEquals(95_000L, statsRepository.lastRecord().session.maxPositionMs);
    }

    // ------------------------------------------------------------ 辅助

    /** 推进时钟并驱动播放核心的周期任务。 */
    private void advance(long totalMs, int ticks) {
        long step = totalMs / Math.max(1, ticks);
        for (int i = 0; i < ticks; i++) {
            clock.advance(step);
            gateway.setPositionMs(gateway.getPositionMs() + step);
            scheduler.tick();
        }
    }

    private void registerEpisode(long episodeId, String url) {
        Episode episode = new Episode();
        episode.id = episodeId;
        episode.feedId = 1L;
        episode.title = "第 " + episodeId + " 期";
        episode.enclosureUrl = url;
        episode.mimeType = "audio/mpeg";
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(episodeId)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(episodeId)).thenReturn(null);
        Feed feed = new Feed();
        feed.id = 1L;
        feed.title = "示例订阅";
        when(feedRepository.findFeedById(1L)).thenReturn(feed);
    }
}
