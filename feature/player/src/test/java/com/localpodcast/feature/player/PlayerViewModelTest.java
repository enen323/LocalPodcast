package com.localpodcast.feature.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Chapter;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.PlaybackStatus;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.repository.BookmarkRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.playback.PlaybackController;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 播放器页 ViewModel 单测。
 *
 * <p>验证界面状态完全由播放核心驱动：标题、播放态、进度、倍速、字幕、章节、
 * 队列长度与错误信息都会如实反映，且不依赖界面临时状态。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MutableLiveData<List<QueueEntry>> queueLiveData;
    private PlaybackQueueRepository queueRepository;
    private PlaybackProgressRepository progressRepository;
    private PlaybackSettingsRepository settingsRepository;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private BookmarkRepository bookmarkRepository;
    private PlaybackController controller;
    private TestPlayerGateway gateway;
    private PlayerViewModel viewModel;

    /** 章节接口返回的内容。 */
    private static final String CHAPTERS_JSON =
            "{\"chapters\":[{\"startTime\":0,\"title\":\"开场\"},"
                    + "{\"startTime\":60,\"title\":\"正题\"}]}";

    @Before
    public void setUp() {
        queueLiveData = new MutableLiveData<>(new ArrayList<>());
        queueRepository = mock(PlaybackQueueRepository.class);
        progressRepository = mock(PlaybackProgressRepository.class);
        settingsRepository = mock(PlaybackSettingsRepository.class);
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        bookmarkRepository = mock(BookmarkRepository.class);
        when(bookmarkRepository.observeBookmarks(anyLong()))
                .thenReturn(new MutableLiveData<>(new ArrayList<Bookmark>()));
        when(queueRepository.observeQueue()).thenReturn(queueLiveData);
        when(settingsRepository.getEnhancements()).thenReturn(PlaybackEnhancements.defaults());
        when(feedRepository.findPlaybackPreferences(anyLong()))
                .thenReturn(PlaybackPreferences.followGlobal());

        gateway = new TestPlayerGateway();
        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, () -> 1_000L, Runnable::run, Runnable::run,
                new NoopScheduler(), url -> CHAPTERS_JSON);
        controller.attachPlayer(gateway);
        viewModel = new PlayerViewModel(controller, episodeRepository, feedRepository,
                settingsRepository, bookmarkRepository, Runnable::run);
        // 观察状态后聚合源才会派发初始值，与界面实际使用方式一致。
        viewModel.getState().observeForever(state -> { });
    }

    @Test
    public void stateStartsEmptyWithoutPlaybackContent() {
        PlayerUiState state = viewModel.getState().getValue();

        assertNotNull(state);
        assertFalse(state.hasContent());
        assertEquals(0L, state.getEpisodeId());
    }

    @Test
    public void playbackContentIsReflectedInTheState() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.title = "第 7 期";
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(7L)).thenReturn(null);

        controller.playNow(7L);

        PlayerUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertTrue(state.hasContent());
        assertEquals(7L, state.getEpisodeId());
        assertEquals("第 7 期", state.getTitle());
    }

    @Test
    public void downloadStateIsLoadedForTheCurrentEpisode() {
        when(episodeRepository.findDownloadState(7L)).thenReturn(DownloadState.COMPLETED);
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);

        controller.playNow(7L);

        assertEquals(DownloadState.COMPLETED, viewModel.getState().getValue().getDownloadState());
    }

    @Test
    public void queueSizeIsExposed() {
        queueLiveData.setValue(Arrays.asList(
                new QueueEntry(1L, "第一", "订阅", 0, 0L, 60_000L),
                new QueueEntry(2L, "第二", "订阅", 1, 0L, 60_000L)));

        assertEquals(2, viewModel.getState().getValue().getQueueSize());
    }

    @Test
    public void chaptersAreExposed() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        episode.chaptersUrl = "https://example.com/chapters.json";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);

        controller.playNow(7L);

        assertTrue(viewModel.getState().getValue().hasChapters());
        assertEquals(2, viewModel.getChapters().getValue().size());
        assertEquals("开场", viewModel.getChapters().getValue().get(0).getTitle());
    }

    @Test
    public void errorIsExposedToTheInterface() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.mediaKind = MediaKind.VIDEO;
        episode.enclosureUrl = "https://example.com/7.mp4";
        episode.mimeType = "video/mp4";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);

        controller.playNow(7L);

        PlaybackError error = viewModel.getState().getValue().getError();
        assertNotNull(error);
        assertTrue(error.getMessage().contains("视频"));
    }

    @Test
    public void speedChangeIsForwardedToThePlaybackCore() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);

        controller.playNow(7L);
        viewModel.setSpeed(1.5f);

        assertEquals(1.5f, viewModel.getState().getValue().getSpeed(), 0.0001f);
    }

    @Test
    public void globalEnhancementUpdateIsForwardedToThePlaybackCore() {
        PlaybackEnhancements enhancements =
                new PlaybackEnhancements(2.0f, 15_000, 0, true, 6, 0);

        viewModel.updateGlobalEnhancements(enhancements);

        assertEquals(2.0f, viewModel.getGlobalEnhancements().getValue().getDefaultSpeed(), 0.0001f);
        verify(settingsRepository).setEnhancements(eq(enhancements));
    }

    @Test
    public void feedPreferenceUpdateIsForwardedToThePlaybackCore() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 3L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);
        controller.playNow(7L);

        PlaybackPreferences preferences = new PlaybackPreferences(1.5f, null, null, null, null);
        viewModel.updateFeedPreferences(preferences);

        verify(feedRepository).updatePlaybackPreferences(eq(3L), eq(preferences));
    }

    @Test
    public void subtitlesCanBeToggled() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        episode.transcriptUrl = "https://example.com/7.vtt";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);

        controller.playNow(7L);
        viewModel.toggleSubtitles();

        assertTrue(viewModel.getState().getValue().isSubtitlesEnabled());
    }

    @Test
    public void localSubtitleIsApplied() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);
        controller.playNow(7L);

        viewModel.applyLocalSubtitle("1\n00:00:01,000 --> 00:00:03,000\n本地字幕\n",
                com.localpodcast.core.parser.subtitle.SubtitleFormat.SRT);

        assertTrue(viewModel.getState().getValue().hasSubtitles());
    }

    @Test
    public void sleepTimerSelectionIsForwarded() {
        viewModel.setSleepTimer(SleepTimerOption.MINUTES_30);

        verify(settingsRepository).setSleepTimerOption(SleepTimerOption.MINUTES_30);
    }

    @Test
    public void playbackSceneIsForwardedToCoreAndPersisted() {
        viewModel.setPlaybackScene(PlaybackScene.WORKOUT);

        verify(settingsRepository).setPlaybackScene(PlaybackScene.WORKOUT);
        assertEquals(PlaybackScene.WORKOUT, viewModel.getPlaybackScene().getValue());
    }

    /** 不执行任何延时任务的调度器。 */
    private static final class NoopScheduler implements com.localpodcast.core.playback.Scheduler {

        @Override
        public void postDelayed(Runnable task, long delayMs) {
        }

        @Override
        public void remove(Runnable task) {
        }
    }
    @Test
    public void addBookmarkSavesCurrentPositionAndTrimmedNote() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.title = "第 7 期";
        episode.enclosureUrl = "https://example.com/7.mp3";
        episode.mimeType = "audio/mpeg";
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(7L)).thenReturn(null);
        controller.playNow(7L);
        controller.seekTo(45_000L);

        viewModel.addBookmark("  重点内容  ");

        verify(bookmarkRepository).addBookmark(7L, 45_000L, "重点内容");
    }

    @Test
    public void addBookmarkWithoutPlaybackContentIsIgnored() {
        viewModel.addBookmark("无内容");

        verify(bookmarkRepository, never()).addBookmark(anyLong(), anyLong(), anyString());
    }

    @Test
    public void deleteBookmarkForwardsToRepository() {
        viewModel.deleteBookmark(12L);

        verify(bookmarkRepository).deleteBookmark(12L);
    }

    @Test
    public void seekingToBookmarkJumpsToStoredPosition() {
        Episode episode = new Episode();
        episode.id = 7L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/7.mp3";
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode);
        controller.playNow(7L);

        viewModel.seekToBookmark(new Bookmark(1L, 7L, 32_000L, "重点", 1_000L));

        assertEquals(32_000L, gateway.getPositionMs());
    }
}
