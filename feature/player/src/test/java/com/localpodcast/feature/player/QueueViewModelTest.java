package com.localpodcast.feature.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.PlaybackStatus;
import com.localpodcast.core.model.QueueEntry;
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
 * 队列页 ViewModel 单测：队列内容、当前项高亮与队列操作。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QueueViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MutableLiveData<List<QueueEntry>> queueLiveData;
    private PlaybackQueueRepository queueRepository;
    private EpisodeRepository episodeRepository;
    private TestPlayerGateway gateway;
    private PlaybackController controller;
    private QueueViewModel viewModel;

    @Before
    public void setUp() {
        queueLiveData = new MutableLiveData<>(new ArrayList<>());
        queueRepository = mock(PlaybackQueueRepository.class);
        PlaybackProgressRepository progressRepository = mock(PlaybackProgressRepository.class);
        PlaybackSettingsRepository settingsRepository = mock(PlaybackSettingsRepository.class);
        episodeRepository = mock(EpisodeRepository.class);
        FeedRepository feedRepository = mock(FeedRepository.class);
        when(queueRepository.observeQueue()).thenReturn(queueLiveData);
        when(settingsRepository.getEnhancements()).thenReturn(PlaybackEnhancements.defaults());
        when(feedRepository.findPlaybackPreferences(anyLong()))
                .thenReturn(PlaybackPreferences.followGlobal());

        gateway = new TestPlayerGateway();
        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, () -> 1_000L, Runnable::run, Runnable::run,
                new NoopScheduler(), url -> null);
        controller.attachPlayer(gateway);
        viewModel = new QueueViewModel(controller);
        // 观察状态后聚合源才会派发初始值，与界面实际使用方式一致。
        viewModel.getState().observeForever(state -> { });
    }

    @Test
    public void queueEntriesAreExposed() {
        queueLiveData.setValue(Arrays.asList(
                new QueueEntry(1L, "第一", "订阅", 0, 0L, 60_000L),
                new QueueEntry(2L, "第二", "订阅", 1, 0L, 60_000L)));

        QueueUiState state = viewModel.getState().getValue();

        assertNotNull(state);
        assertEquals(2, state.getSize());
        assertFalse(state.isEmpty());
    }

    @Test
    public void currentEpisodeIsReportedForHighlighting() {
        com.localpodcast.core.model.Episode episode = new com.localpodcast.core.model.Episode();
        episode.id = 5L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/5.mp3";
        episode.mimeType = "audio/mpeg";
        when(episodeRepository.findEpisodeById(5L)).thenReturn(episode);

        controller.playNow(5L);

        assertEquals(5L, viewModel.getState().getValue().getCurrentEpisodeId());
    }

    @Test
    public void emptyQueueIsReported() {
        queueLiveData.setValue(Collections.emptyList());

        assertTrue(viewModel.getState().getValue().isEmpty());
    }

    @Test
    public void removingAnItemIsForwardedToThePlaybackCore() {
        viewModel.remove(3L);

        verify(queueRepository).removeFromQueue(3L);
    }

    @Test
    public void reorderingIsForwardedToThePlaybackCore() {
        viewModel.move(0, 2);

        verify(queueRepository).moveInQueue(0, 2);
    }

    @Test
    public void clearingIsForwardedToThePlaybackCore() {
        viewModel.clear();

        verify(queueRepository).clearQueue();
    }

    @Test
    public void playingAnItemIsForwardedToThePlaybackCore() {
        com.localpodcast.core.model.Episode episode = new com.localpodcast.core.model.Episode();
        episode.id = 5L;
        episode.feedId = 1L;
        episode.enclosureUrl = "https://example.com/5.mp3";
        episode.mimeType = "audio/mpeg";
        when(episodeRepository.findEpisodeById(5L)).thenReturn(episode);

        viewModel.playItem(5L);

        assertEquals(5L, gateway.preparedEpisodeId());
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
}
