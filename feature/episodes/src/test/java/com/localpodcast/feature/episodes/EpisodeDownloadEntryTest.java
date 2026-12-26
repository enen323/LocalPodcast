package com.localpodcast.feature.episodes;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.repository.DownloadService;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 剧集列表下载入口单测：下载按钮按当前下载状态执行对应操作，
 * 未下载时入队、排队中时取消、下载中时暂停、已暂停时继续、失败时重试、
 * 已完成时删除。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeDownloadEntryTest {

    private static final long EPISODE_ID = 7L;

    private DownloadService downloadService;
    private DownloadGuard downloadGuard;
    private TestEpisodeListFragment fragment;

    @Before
    public void setUp() {
        downloadService = mock(DownloadService.class);
        downloadGuard = mock(DownloadGuard.class);
        fragment = new TestEpisodeListFragment();
        fragment.downloadService = downloadService;
        fragment.downloadGuard = downloadGuard;
        fragment.taskRunner = Runnable::run;
    }

    @Test
    public void notDownloadedEpisodeIsQueued() {
        fragment.onDownloadClicked(item(null));

        verify(downloadService).enqueue(EPISODE_ID);
    }

    @Test
    public void queuedEpisodeIsCancelled() {
        fragment.onDownloadClicked(item(DownloadState.QUEUED));

        verify(downloadService).cancel(EPISODE_ID);
    }

    @Test
    public void downloadingEpisodeIsPaused() {
        fragment.onDownloadClicked(item(DownloadState.DOWNLOADING));

        verify(downloadService).pause(EPISODE_ID);
    }

    @Test
    public void pausedEpisodeIsResumed() {
        fragment.onDownloadClicked(item(DownloadState.PAUSED));

        verify(downloadService).resume(EPISODE_ID);
    }

    @Test
    public void failedEpisodeIsRetried() {
        fragment.onDownloadClicked(item(DownloadState.FAILED));

        verify(downloadService).retry(EPISODE_ID);
    }

    @Test
    public void completedEpisodeIsDeleted() {
        when(downloadGuard.isCurrentlyPlaying(EPISODE_ID)).thenReturn(false);

        fragment.onDownloadClicked(item(DownloadState.COMPLETED));

        verify(downloadService).deleteDownload(EPISODE_ID);
    }

    @Test
    public void nullItemIsIgnored() {
        fragment.onDownloadClicked(null);

        verifyNoInteractions(downloadService);
    }

    private EpisodeItem item(DownloadState state) {
        Episode episode = new Episode();
        episode.id = EPISODE_ID;
        episode.feedId = 1L;
        episode.title = "剧集";
        episode.enclosureUrl = "https://example.com/episode.mp3";
        return new EpisodeItem(episode, "订阅", 0L, false, state, null, false);
    }

    /** 供测试使用的剧集列表页。 */
    private static final class TestEpisodeListFragment extends EpisodeListFragment {

        @Override
        protected void onLoadMore() {
        }

        @Override
        public void onFavoriteToggled(EpisodeItem item) {
        }
    }
}
