package com.localpodcast.feature.episodes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.widget.FrameLayout;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.repository.DownloadService;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 剧集列表下载入口单测（DL-01、DL-11）：按钮图标随下载状态变化，点击触发对应操作。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeDownloadActionTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private Context context;
    private EpisodeAdapter adapter;
    private EpisodeAdapter.Listener listener;
    private EpisodeItem item;

    @Before
    public void setUp() {
        context = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
        listener = mock(EpisodeAdapter.Listener.class);
        adapter = new EpisodeAdapter(listener);
        item = new EpisodeItem(new com.localpodcast.core.model.Episode(), "订阅", 0L, false,
                null, null, false);
    }

    @Test
    public void downloadIconIsShownWhenNotDownloaded() {
        EpisodeAdapter.EpisodeViewHolder holder = createHolder();

        holder.bind(item);

        assertEquals(R.drawable.ic_download,
                shadowOf(downloadButton(holder).getDrawable()).getCreatedFromResId());
    }

    @Test
    public void downloadIconIsShownWhenCompleted() {
        EpisodeAdapter.EpisodeViewHolder holder = createHolder();
        EpisodeItem downloaded = new EpisodeItem(new com.localpodcast.core.model.Episode(), "订阅",
                0L, false, DownloadState.COMPLETED, null, true);

        holder.bind(downloaded);

        assertEquals(R.drawable.ic_download_done,
                shadowOf(downloadButton(holder).getDrawable()).getCreatedFromResId());
    }

    @Test
    public void clickingDownloadButtonNotifiesTheListener() {
        EpisodeAdapter.EpisodeViewHolder holder = createHolder();

        holder.bind(item);
        downloadButton(holder).performClick();

        verify(listener).onDownloadClicked(item);
    }

    @Test
    public void episodeDetailDownloadActionEnqueuesWhenNotDownloaded() {
        DownloadService service = mock(DownloadService.class);
        DownloadGuard guard = mock(DownloadGuard.class);
        FakeEpisodeRepository repository = new FakeEpisodeRepository();
        repository.add(1L, 5L, "剧集", 1_000L);
        EpisodeDetailViewModel viewModel = new EpisodeDetailViewModel(repository, null, service, guard,
                Runnable::run);
        viewModel.load(1L);

        viewModel.toggleDownload();

        verify(service).enqueue(1L);
    }

    @Test
    public void episodeDetailDownloadActionReportsPlayingState() {
        DownloadService service = mock(DownloadService.class);
        DownloadGuard guard = mock(DownloadGuard.class);
        when(guard.isCurrentlyPlaying(1L)).thenReturn(true);
        FakeEpisodeRepository repository = new FakeEpisodeRepository();
        repository.add(1L, 5L, "剧集", 1_000L);
        EpisodeDetailViewModel viewModel = new EpisodeDetailViewModel(repository, null, service, guard,
                Runnable::run);
        viewModel.load(1L);

        assertTrue(viewModel.isCurrentlyPlaying());
    }

    /** 条目中的下载按钮。 */
    private static android.widget.ImageView downloadButton(EpisodeAdapter.EpisodeViewHolder holder) {
        return holder.itemView.findViewById(R.id.download);
    }

    private EpisodeAdapter.EpisodeViewHolder createHolder() {
        FrameLayout parent = new FrameLayout(context);
        return adapter.onCreateViewHolder(parent, 0);
    }
}
