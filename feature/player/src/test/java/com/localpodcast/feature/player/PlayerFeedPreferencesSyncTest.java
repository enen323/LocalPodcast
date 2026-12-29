package com.localpodcast.feature.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.repository.BookmarkRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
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
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 播放器页订阅偏好同步单测。
 *
 * <p>覆盖：没有播放内容时反复刷新订阅偏好不会形成回环（界面观察与刷新互相触发
 * 会让主线程陷入无限派发）；同一个订阅只读取一次；切换到另一个订阅后重新读取。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerFeedPreferencesSyncTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private PlaybackQueueRepository queueRepository;
    private PlaybackProgressRepository progressRepository;
    private PlaybackSettingsRepository settingsRepository;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private PlaybackController controller;
    private PlayerViewModel viewModel;

    @Before
    public void setUp() {
        queueRepository = mock(PlaybackQueueRepository.class);
        progressRepository = mock(PlaybackProgressRepository.class);
        settingsRepository = mock(PlaybackSettingsRepository.class);
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        when(queueRepository.observeQueue()).thenReturn(new MutableLiveData<>(new ArrayList<QueueEntry>()));
        when(settingsRepository.getEnhancements()).thenReturn(PlaybackEnhancements.defaults());

        controller = new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, () -> 1_000L, Runnable::run, Runnable::run,
                new NoopScheduler(), url -> "{}");
        controller.attachPlayer(new TestPlayerGateway());
        viewModel = new PlayerViewModel(controller, episodeRepository, feedRepository,
                settingsRepository, mock(BookmarkRepository.class), Runnable::run);
        viewModel.getState().observeForever(state -> { });
    }

    @Test
    public void refreshingFeedPreferencesWithoutPlaybackDoesNotLoop() {
        AtomicInteger notifications = new AtomicInteger();
        viewModel.getFeedPreferences().observeForever(preferences -> {
            if (notifications.incrementAndGet() > 5) {
                throw new IllegalStateException("订阅偏好刷新形成了回环");
            }
            viewModel.reloadFeedPreferences();
        });

        assertTrue("订阅偏好不应被反复发布", notifications.get() <= 5);
    }

    @Test
    public void feedPreferencesAreReadOnceForTheSameFeed() {
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode(7L, 3L));

        controller.playNow(7L);
        // 播放核心自己也会读取一次订阅偏好，这里只关注界面侧的重复读取。
        clearInvocations(feedRepository);

        viewModel.reloadFeedPreferences();
        viewModel.reloadFeedPreferences();

        verify(feedRepository, never()).findPlaybackPreferences(anyLong());
    }

    @Test
    public void feedPreferencesFollowTheCurrentFeed() {
        when(episodeRepository.findEpisodeById(7L)).thenReturn(episode(7L, 3L));
        when(episodeRepository.findEpisodeById(8L)).thenReturn(episode(8L, 5L));
        when(feedRepository.findPlaybackPreferences(3L))
                .thenReturn(new PlaybackPreferences(1.25f, null, null, null, null));
        when(feedRepository.findPlaybackPreferences(5L))
                .thenReturn(new PlaybackPreferences(1.5f, null, null, null, null));

        controller.playNow(7L);
        assertEquals(1.25f, viewModel.getFeedPreferences().getValue().getPlaybackSpeedOverride(),
                0.0001f);

        controller.playNow(8L);
        assertEquals(1.5f, viewModel.getFeedPreferences().getValue().getPlaybackSpeedOverride(),
                0.0001f);
    }

    private static Episode episode(long id, long feedId) {
        Episode episode = new Episode();
        episode.id = id;
        episode.feedId = feedId;
        episode.title = "第 " + id + " 期";
        episode.enclosureUrl = "https://example.com/" + id + ".mp3";
        episode.mimeType = "audio/mpeg";
        episode.mediaKind = MediaKind.AUDIO;
        return episode;
    }

    /** 不执行任何延时任务的调度器。 */
    private static final class NoopScheduler implements Scheduler {

        @Override
        public void postDelayed(Runnable task, long delayMs) {
        }

        @Override
        public void remove(Runnable task) {
        }
    }
}
