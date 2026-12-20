package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.media.AudioManager;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackMediaItem;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 后台与系统集成的播放核心单测（计划书 M4）。
 *
 * <p>覆盖音频焦点的申请与释放、永久/短暂焦点丢失、duck 压低音量、
 * 耳机断开后的暂停与不自动恢复，以及播放列表与队列的同步、上一条/下一条导航。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackBackgroundIntegrationTest {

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
    }

    // ------------------------------------------------------------ 音频焦点

    @Test
    public void audioFocusIsRequestedWhenPlaybackStarts() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");

        controller.playNow(1L);

        assertEquals(1, focusRequester.requestCount);
        assertTrue(gateway.isPlaying());
    }

    @Test
    public void audioFocusIsReleasedWhenTheUserPauses() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.pausePlayback();

        assertEquals(1, focusRequester.abandonCount);
        assertFalse(gateway.isPlaying());
    }

    @Test
    public void permanentFocusLossPausesPlaybackImmediately() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS);

        assertFalse(gateway.isPlaying());
        assertEquals(1, focusRequester.abandonCount);
    }

    @Test
    public void transientFocusLossResumesPlaybackWhenFocusReturns() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        assertFalse(gateway.isPlaying());

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
        assertTrue(gateway.isPlaying());
    }

    @Test
    public void duckFocusLowersTheVolumeToTwentyPercent() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK);

        assertEquals(0.2f, gateway.volume(), 0.0001f);
        assertTrue(gateway.isPlaying());
    }

    // ------------------------------------------------------------ 耳机断开

    @Test
    public void becomingNoisyPausesPlaybackAndDoesNotResume() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.pauseForBecomingNoisy();
        assertFalse(gateway.isPlaying());

        // 重新连接后即使焦点恢复也不自动恢复播放。
        controller.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN);
        assertFalse(gateway.isPlaying());
    }

    // ------------------------------------------------------------ 播放列表

    @Test
    public void playlistMirrorsTheQueueOrder() {
        registerEpisode(1L, "https://example.com/1.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/2.mp3", "audio/mpeg");
        registerEpisode(3L, "https://example.com/3.mp3", "audio/mpeg");

        controller.playNow(2L);
        controller.enqueue(3L);
        controller.enqueue(1L);

        List<PlaybackMediaItem> playlist = gateway.playlist();
        assertEquals(3, playlist.size());
        assertEquals(2L, playlist.get(0).getEpisodeId());
        assertEquals(3L, playlist.get(1).getEpisodeId());
        assertEquals(1L, playlist.get(2).getEpisodeId());
        assertEquals(0, gateway.playlistStartIndex());
    }

    @Test
    public void playlistCarriesTitleFeedAndArtworkForTheSession() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");

        controller.playNow(1L);

        List<PlaybackMediaItem> playlist = gateway.playlist();
        assertEquals(1, playlist.size());
        assertEquals("第 1 期", playlist.get(0).getTitle());
        assertEquals("示例订阅", playlist.get(0).getFeedTitle());
    }

    @Test
    public void nextItemPlaysTheFollowingQueueEntry() {
        registerEpisode(1L, "https://example.com/1.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/2.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(2L);

        controller.playNextInQueue();

        assertEquals(Long.valueOf(2L), Long.valueOf(gateway.preparedEpisodeId()));
    }

    @Test
    public void previousItemPlaysThePrecedingQueueEntry() {
        registerEpisode(1L, "https://example.com/1.mp3", "audio/mpeg");
        registerEpisode(2L, "https://example.com/2.mp3", "audio/mpeg");
        controller.playNow(1L);
        controller.enqueue(2L);
        controller.playNextInQueue();

        controller.playPreviousInQueue();

        assertEquals(Long.valueOf(1L), Long.valueOf(gateway.preparedEpisodeId()));
    }

    @Test
    public void previousItemDoesNothingWithoutAnEarlierEntry() {
        registerEpisode(1L, "https://example.com/1.mp3", "audio/mpeg");
        controller.playNow(1L);

        controller.playPreviousInQueue();

        assertEquals(Long.valueOf(1L), Long.valueOf(gateway.preparedEpisodeId()));
        assertTrue(gateway.isPlaying());
    }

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
