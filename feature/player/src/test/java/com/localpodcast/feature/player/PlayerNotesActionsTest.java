package com.localpodcast.feature.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.NotesRepository;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.playback.PlaybackController;
import com.localpodcast.core.playback.Scheduler;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * 播放器页书签与片段剪藏操作单测。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerNotesActionsTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private PlaybackQueueRepository queueRepository;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private PlaybackController controller;
    private NotesRepository notesRepository;
    private PlayerViewModel viewModel;

    @Before
    public void setUp() {
        MutableLiveData<List<QueueEntry>> queueLiveData = new MutableLiveData<>(new ArrayList<>());
        queueRepository = mock(PlaybackQueueRepository.class);
        PlaybackProgressRepository progressRepository = mock(PlaybackProgressRepository.class);
        PlaybackSettingsRepository settingsRepository = mock(PlaybackSettingsRepository.class);
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        notesRepository = mock(NotesRepository.class);
        when(queueRepository.observeQueue()).thenReturn(queueLiveData);
        when(settingsRepository.getEnhancements()).thenReturn(PlaybackEnhancements.defaults());
        when(feedRepository.findPlaybackPreferences(anyLong()))
                .thenReturn(PlaybackPreferences.followGlobal());

        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, () -> 1_000L, Runnable::run, Runnable::run,
                new NoopScheduler(), url -> null);
        controller.attachPlayer(new TestPlayerGateway());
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

        viewModel = new PlayerViewModel(controller, episodeRepository, feedRepository,
                settingsRepository, Runnable::run, notesRepository);
        viewModel.getState().observeForever(state -> { });
        viewModel.getMessages().observeForever(event -> { });
    }

    @Test
    public void addBookmarkUsesCurrentPositionAndPostsMessage() {
        viewModel.addBookmark("重点", "回听");
        verify(notesRepository).addBookmark(7L, 0L, "重点", "回听");
        Event<String> event = viewModel.getMessages().getValue();
        assertNotNull(event);
        assertEquals("书签已添加", event.peek());
    }

    @Test
    public void addClipDelegatesAndReportsInvalidRange() {
        viewModel.addClip(1_000L, 4_000L, "片段", "备注");
        verify(notesRepository).addClip(7L, 1_000L, 4_000L, "片段", "备注");

        doThrow(new IllegalArgumentException("片段开始时间必须早于结束时间"))
                .when(notesRepository).addClip(7L, 5_000L, 1_000L, "", "");
        viewModel.addClip(5_000L, 1_000L, "", "");
        Event<String> event = viewModel.getMessages().getValue();
        assertNotNull(event);
        assertEquals("片段开始时间必须早于结束时间", event.peek());
    }

    private static final class NoopScheduler implements Scheduler {

        @Override
        public void postDelayed(Runnable task, long delayMs) {
        }

        @Override
        public void remove(Runnable task) {
        }
    }
}
