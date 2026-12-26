package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 划掉任务时的收尾行为单测（验收项 BG-07）。
 *
 * <p>覆盖：保存播放进度、停止播放、释放音频焦点、移除通知并退出前台，
 * 以及重新打开后可以从上次进度续播。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackTaskRemovalTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private PlaybackFakes.FakeQueueRepository queueRepository;
    private PlaybackFakes.FakeProgressRepository progressRepository;
    private PlaybackFakes.FakeSettingsRepository settingsRepository;
    private PlaybackFakes.FakePlayerGateway gateway;
    private FakeAudioFocusRequester focusRequester;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private PlaybackController controller;
    private RecordingNotifier notifier;

    @Before
    public void setUp() {
        queueRepository = new PlaybackFakes.FakeQueueRepository();
        progressRepository = new PlaybackFakes.FakeProgressRepository();
        settingsRepository = new PlaybackFakes.FakeSettingsRepository();
        gateway = new PlaybackFakes.FakePlayerGateway();
        focusRequester = new FakeAudioFocusRequester();
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        when(feedRepository.findPlaybackPreferences(1L)).thenReturn(PlaybackPreferences.followGlobal());
        when(episodeRepository.checkLocalMedia(anyLong())).thenReturn(LocalMediaCheck.none());
        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, new PlaybackFakes.FakeClock(1_000L),
                Runnable::run, Runnable::run, new PlaybackFakes.FakeScheduler(), url -> null,
                null, focusRequester);
        controller.attachPlayer(gateway);
        notifier = new RecordingNotifier();
    }

    @Test
    public void removingTheTaskSavesProgressStopsPlaybackAndCleansUp() {
        registerEpisode(1L);
        controller.playNow(1L);
        gateway.setPositionMs(30_000L);

        new PlaybackTaskRemoval(controller, notifier).handle();

        assertEquals("进度必须落库", 30_000L, progressRepository.findProgress(1L).positionMs);
        assertFalse("播放必须停止", gateway.isPlaying());
        assertEquals("音频焦点必须释放", 1, focusRequester.abandonCount);
        assertTrue("通知必须移除", notifier.notificationCancelled);
        assertTrue("必须退出前台", notifier.foregroundStopped);
    }

    @Test
    public void stoppingPlaybackReleasesTheAudioFocus() {
        registerEpisode(1L);
        controller.playNow(1L);
        assertEquals(1, focusRequester.requestCount);

        controller.stopPlayback();

        assertEquals(1, focusRequester.abandonCount);
        assertFalse(gateway.isPlaying());
    }

    @Test
    public void reopeningAfterRemovalResumesFromTheSavedPosition() {
        registerEpisode(1L);
        controller.playNow(1L);
        gateway.setPositionMs(42_000L);
        new PlaybackTaskRemoval(controller, notifier).handle();

        PlaybackController reopened = new PlaybackController(queueRepository, progressRepository,
                settingsRepository, episodeRepository, feedRepository, new PlaybackFakes.FakeClock(2_000L),
                Runnable::run, Runnable::run, new PlaybackFakes.FakeScheduler(), url -> null,
                null, focusRequester);
        reopened.attachPlayer(gateway);
        reopened.restoreSession();

        assertEquals("重新打开后应当从上次进度续播", 42_000L, gateway.getPositionMs());
        assertEquals(Long.valueOf(1L), Long.valueOf(gateway.preparedEpisodeId()));
    }

    private void registerEpisode(long episodeId) {
        Episode episode = new Episode();
        episode.id = episodeId;
        episode.feedId = 1L;
        episode.title = "第 " + episodeId + " 期";
        episode.enclosureUrl = "https://example.com/a.mp3";
        episode.mimeType = "audio/mpeg";
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(episodeId)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(episodeId)).thenReturn(null);
        Feed feed = new Feed();
        feed.id = 1L;
        feed.title = "示例订阅";
        when(feedRepository.findFeedById(1L)).thenReturn(feed);
    }

    /** 测试替身：记录通知与前台状态的清理动作。 */
    private static final class RecordingNotifier implements PlaybackTaskRemoval.Notifier {

        boolean notificationCancelled;
        boolean foregroundStopped;

        @Override
        public void cancelNotification() {
            notificationCancelled = true;
        }

        @Override
        public void stopForeground() {
            foregroundStopped = true;
        }
    }

    /** 测试替身：记录音频焦点的申请与释放。 */
    private static final class FakeAudioFocusRequester implements AudioFocusRequester {

        int requestCount;
        int abandonCount;
        OnFocusChangeListener listener;

        @Override
        public boolean requestFocus() {
            requestCount++;
            return true;
        }

        @Override
        public void abandonFocus() {
            abandonCount++;
        }

        @Override
        public void setOnFocusChangeListener(OnFocusChangeListener newListener) {
            this.listener = newListener;
        }
    }
}
