package com.localpodcast.feature.discover;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.feature.discover.databinding.FragmentDiscoverBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 播客发现页：分类 Tab + 热门/分类推荐卡片列表 + 一键订阅。
 *
 * <p>仅在页面打开、切换分类或手动刷新时按需请求在线目录；
 * 离线或关闭发现时不发起请求并给出明确状态。
 */
@AndroidEntryPoint
public class DiscoverFragment extends Fragment implements DiscoverAdapter.Listener {

    private static final String[] CATEGORY_IDS = {
            DiscoverViewModel.CATEGORY_TOP,
            DiscoverViewModel.CATEGORY_TECHNOLOGY,
            DiscoverViewModel.CATEGORY_NEWS,
            DiscoverViewModel.CATEGORY_COMEDY,
            DiscoverViewModel.CATEGORY_BUSINESS,
            DiscoverViewModel.CATEGORY_EDUCATION,
            DiscoverViewModel.CATEGORY_HEALTH,
            DiscoverViewModel.CATEGORY_SPORTS,
            DiscoverViewModel.CATEGORY_ARTS,
            DiscoverViewModel.CATEGORY_SCIENCE,
            DiscoverViewModel.CATEGORY_HISTORY,
            DiscoverViewModel.CATEGORY_MUSIC
    };

    private static final int[] CATEGORY_LABELS = {
            R.string.feature_discover_tab_top,
            R.string.feature_discover_tab_technology,
            R.string.feature_discover_tab_news,
            R.string.feature_discover_tab_comedy,
            R.string.feature_discover_tab_business,
            R.string.feature_discover_tab_education,
            R.string.feature_discover_tab_health,
            R.string.feature_discover_tab_sports,
            R.string.feature_discover_tab_arts,
            R.string.feature_discover_tab_science,
            R.string.feature_discover_tab_history,
            R.string.feature_discover_tab_music
    };

    private FragmentDiscoverBinding binding;
    private DiscoverViewModel viewModel;
    private DiscoverAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDiscoverBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new DiscoverAdapter(this);
        binding.discoverList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.discoverList.setAdapter(adapter);

        setupTabs();

        viewModel = new ViewModelProvider(this).get(DiscoverViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });

        binding.swipeRefresh.setOnRefreshListener(() -> viewModel.refresh());
        binding.retryButton.setOnClickListener(v -> viewModel.refresh());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.refreshAvailability();
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void onSubscribeClicked(DiscoverItem item) {
        if (viewModel != null) {
            viewModel.subscribe(item);
        }
    }

    private void setupTabs() {
        for (int i = 0; i < CATEGORY_IDS.length; i++) {
            TabLayout.Tab tab = binding.categoryTabs.newTab()
                    .setText(CATEGORY_LABELS[i])
                    .setTag(CATEGORY_IDS[i]);
            binding.categoryTabs.addTab(tab, i == 0);
        }
        binding.categoryTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (viewModel != null && tab.getTag() instanceof String) {
                    viewModel.selectCategory((String) tab.getTag());
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                // 无需处理
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                if (viewModel != null) {
                    viewModel.refresh();
                }
            }
        });
    }

    private void render(DiscoverUiState state) {
        if (binding == null || state == null) {
            return;
        }
        syncSelectedTab(state.getSelectedCategory());
        adapter.submit(state.getItems(), state.getSubscribedFeedUrls());

        boolean hasItems = !state.getItems().isEmpty();
        boolean loading = state.isLoading();
        binding.swipeRefresh.setRefreshing(loading && hasItems);
        binding.progress.setVisibility(loading && !hasItems ? View.VISIBLE : View.GONE);

        if (!state.isAvailable()) {
            binding.discoverList.setVisibility(View.GONE);
            showState(state.isDisabled()
                            ? R.string.feature_discover_disabled_title
                            : R.string.feature_discover_offline_title,
                    state.isDisabled()
                            ? R.string.feature_discover_disabled_message
                            : R.string.feature_discover_offline_message,
                    false);
            return;
        }
        if (hasItems) {
            binding.stateContainer.setVisibility(View.GONE);
            binding.discoverList.setVisibility(View.VISIBLE);
            return;
        }
        binding.discoverList.setVisibility(View.GONE);
        if (loading) {
            binding.stateContainer.setVisibility(View.GONE);
            return;
        }
        if (state.hasError()) {
            showState(R.string.feature_discover_error_title,
                    R.string.feature_discover_error_message, true);
        } else {
            showState(R.string.feature_discover_empty_title,
                    R.string.feature_discover_empty_message, true);
        }
    }

    private void showState(int titleRes, int messageRes, boolean retryVisible) {
        binding.stateContainer.setVisibility(View.VISIBLE);
        binding.stateTitle.setText(titleRes);
        binding.stateMessage.setText(messageRes);
        binding.retryButton.setVisibility(retryVisible ? View.VISIBLE : View.GONE);
    }

    private void syncSelectedTab(String category) {
        if (category == null) {
            return;
        }
        for (int i = 0; i < binding.categoryTabs.getTabCount(); i++) {
            TabLayout.Tab tab = binding.categoryTabs.getTabAt(i);
            if (tab != null && category.equals(tab.getTag())) {
                if (binding.categoryTabs.getSelectedTabPosition() != i) {
                    tab.select();
                }
                return;
            }
        }
    }
}
