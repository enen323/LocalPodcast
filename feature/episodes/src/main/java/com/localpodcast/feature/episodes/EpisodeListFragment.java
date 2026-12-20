package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.navigation.NavigationTarget;

/**
 * 剧集列表页基类：统一处理适配器、滚动加载与条目交互。
 */
public abstract class EpisodeListFragment extends Fragment implements EpisodeAdapter.Listener {

    /** 剧集列表适配器。 */
    protected EpisodeAdapter adapter;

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
