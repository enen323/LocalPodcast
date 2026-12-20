package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.navigation.NavigationTarget;

import javax.inject.Inject;

/**
 * 剧集列表页基类：统一处理适配器、滚动加载与条目交互。
 */
public abstract class EpisodeListFragment extends Fragment implements EpisodeAdapter.Listener {

    /** 剧集列表适配器。 */
    protected EpisodeAdapter adapter;

    /** 下载服务：单集下载、暂停、继续、取消、重试与删除。 */
    @Inject
    protected DownloadService downloadService;

    /** 播放守卫：删除正在播放的下载前需要提示。 */
    @Inject
    protected DownloadGuard downloadGuard;

    /** 后台执行器。 */
    @Inject
    protected TaskRunner taskRunner;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
    }

    /**
     * 初始化列表：适配器、布局管理器与滚动到底加载更多。
     */
    protected void setupList(RecyclerView list) {
        adapter = new EpisodeAdapter(this);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy <= 0) {
                    return;
                }
                RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
                if (!(manager instanceof LinearLayoutManager)) {
                    return;
                }
                LinearLayoutManager layoutManager = (LinearLayoutManager) manager;
                int lastVisible = layoutManager.findLastVisibleItemPosition();
                int total = layoutManager.getItemCount();
                if (total > 0 && total - lastVisible <= 3) {
                    onLoadMore();
                }
            }
        });
    }

    /** 滚动到底时加载下一页。 */
    protected abstract void onLoadMore();

    @Override
    public void onEpisodeClicked(EpisodeItem item) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openEpisodeDetail(item.getEpisodeId());
        }
    }

    /**
     * 收藏 / 取消收藏。
     */
    @Override
    public abstract void onFavoriteToggled(EpisodeItem item);

    /**
     * 下载操作：按当前下载状态执行对应动作。
     *
     * <p>未下载 → 开始下载；排队中 → 取消；下载中 → 暂停；已暂停 → 继续；
     * 失败 → 重试；已完成 → 删除（正在播放时先确认）。
     */
    @Override
    public void onDownloadClicked(EpisodeItem item) {
        if (item == null) {
            return;
        }
        DownloadState state = item.getDownloadState();
        long episodeId = item.getEpisodeId();
        if (state == null) {
            run(() -> downloadService.enqueue(episodeId));
            return;
        }
        switch (state) {
            case QUEUED:
                run(() -> downloadService.cancel(episodeId));
                break;
            case DOWNLOADING:
                run(() -> downloadService.pause(episodeId));
                break;
            case PAUSED:
                run(() -> downloadService.resume(episodeId));
                break;
            case FAILED:
                run(() -> downloadService.retry(episodeId));
                break;
            case COMPLETED:
            default:
                confirmDeleteDownload(item);
                break;
        }
    }

    /** 删除已完成的下载；正在播放时先提示。 */
    private void confirmDeleteDownload(EpisodeItem item) {
        if (downloadGuard == null || !downloadGuard.isCurrentlyPlaying(item.getEpisodeId())) {
            run(() -> downloadService.deleteDownload(item.getEpisodeId()));
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_episodes_delete_download_confirm_title)
                .setMessage(R.string.feature_episodes_delete_download_confirm_message)
                .setNegativeButton(R.string.feature_episodes_cancel, null)
                .setPositiveButton(R.string.feature_episodes_delete_download_confirm,
                        (dialog, which) -> run(() ->
                                downloadService.deleteDownload(item.getEpisodeId())))
                .show();
    }

    /** 在后台线程执行下载相关写操作。 */
    private void run(Runnable action) {
        if (taskRunner == null) {
            action.run();
            return;
        }
        taskRunner.execute(action);
    }

    /**
     * 立即播放：替换队列并播放该剧集，随后进入播放器页。
     *
     * <p>播放动作由宿主应用统一发起（播放需要启动播放服务），
     * 功能模块之间不直接依赖播放核心。
     */
    @Override
    public void onPlayClicked(EpisodeItem item) {
        if (item == null) {
            return;
        }
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisode(item.getEpisodeId());
        }
    }
}
