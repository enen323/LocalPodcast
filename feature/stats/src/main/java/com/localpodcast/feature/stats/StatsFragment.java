package com.localpodcast.feature.stats;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.UnplayedEpisode;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.feature.stats.databinding.FragmentStatsBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 统计页：概览（今日 / 近 7 日 / 累计时长、已听剧集数与订阅收听排行）、
 * 未听列表与播放历史三个标签页。
 *
 * <p>数据来自 Room 的 LiveData，播放结束、取消订阅或重置进度后自动刷新；
 * 页面只读观察 ViewModel 暴露的不可变状态，不直接访问数据库。
 */
@AndroidEntryPoint
public class StatsFragment extends Fragment implements StatsAdapter.Listener {

    private FragmentStatsBinding binding;
    private StatsViewModel viewModel;
    private StatsAdapter adapter;

    /** 当前标签页。 */
    private StatsTab currentTab = StatsTab.OVERVIEW;

    /** 最近一次收到的界面状态。 */
    private StatsUiState currentState = StatsUiState.empty();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStatsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(StatsViewModel.class);

        adapter = new StatsAdapter(requireContext(), this);
        binding.statsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.statsList.setAdapter(adapter);

        setupTabs();

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading -> {
            if (binding == null) {
                return;
            }
            binding.statsProgress.setVisibility(
                    Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // 回到前台时重新计算"今日 / 近 7 日"的时间窗口，跨天后数值随之滚动。
        if (viewModel != null) {
            viewModel.refreshWindow();
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    /** 建立三个标签页。 */
    private void setupTabs() {
        TabLayout tabs = binding.statsTabs;
        tabs.addTab(tabs.newTab().setText(R.string.feature_stats_tab_overview));
        tabs.addTab(tabs.newTab().setText(R.string.feature_stats_tab_unplayed));
        tabs.addTab(tabs.newTab().setText(R.string.feature_stats_tab_history));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tabPositionToTab(tab.getPosition());
                submitItems();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                // 无需处理
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                // 无需处理
            }
        });
    }

    /** 渲染界面状态。 */
    private void render(StatsUiState state) {
        currentState = state == null ? StatsUiState.empty() : state;
        submitItems();
    }

    /** 按当前标签页重建列表条目。 */
    private void submitItems() {
        if (binding == null || adapter == null) {
            return;
        }
        adapter.submitList(StatsListBuilder.build(currentTab, currentState, requireContext()));
    }

    /** 标签页下标转枚举。 */
    private static StatsTab tabPositionToTab(int position) {
        switch (position) {
            case 1:
                return StatsTab.UNPLAYED;
            case 2:
                return StatsTab.HISTORY;
            case 0:
            default:
                return StatsTab.OVERVIEW;
        }
    }

    // ------------------------------------------------------------ 列表交互

    @Override
    public void onUnplayedClicked(UnplayedEpisode episode) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisode(episode.getEpisodeId());
        }
    }

    @Override
    public void onUnplayedReset(UnplayedEpisode episode) {
        viewModel.resetProgress(episode.getEpisodeId());
        if (binding != null) {
            Snackbar.make(binding.getRoot(), R.string.feature_stats_reset_progress_done,
                    Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onHistoryClicked(PlaybackHistoryItem item) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openEpisodeDetail(item.getEpisodeId());
        }
    }

    @Override
    public void onHistoryPlay(PlaybackHistoryItem item) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisodeFrom(item.getEpisodeId(), item.getLastPositionMs());
        }
    }

    @Override
    public void onClearHistory() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_stats_clear_history_title)
                .setMessage(R.string.feature_stats_clear_history_message)
                .setNegativeButton(R.string.feature_stats_cancel, null)
                .setPositiveButton(R.string.feature_stats_clear_history_confirm,
                        (dialog, which) -> viewModel.clearHistory())
                .show();
    }
}
