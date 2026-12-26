package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.feature.episodes.databinding.FragmentEpisodesBinding;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 全部剧集页：跨订阅浏览剧集，支持分类与状态筛选、分页加载。
 */
@AndroidEntryPoint
public class EpisodesFragment extends EpisodeListFragment {

    private FragmentEpisodesBinding binding;
    private EpisodesViewModel viewModel;
    private String renderedCategorySignature = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEpisodesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupList(binding.episodeList);

        viewModel = new ViewModelProvider(this).get(EpisodesViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getCategories().observe(getViewLifecycleOwner(), this::renderCategories);

        binding.swipeRefresh.setOnRefreshListener(() -> viewModel.refresh());
        binding.filterAll.setOnClickListener(v -> viewModel.selectFilter(EpisodeFilter.ALL));
        binding.filterUnplayed.setOnClickListener(v -> viewModel.selectFilter(EpisodeFilter.UNPLAYED));
        binding.filterDownloaded.setOnClickListener(v -> viewModel.selectFilter(EpisodeFilter.DOWNLOADED));
        binding.filterFavorite.setOnClickListener(v -> viewModel.selectFilter(EpisodeFilter.FAVORITE));
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    protected void onLoadMore() {
        viewModel.loadNextPage();
    }

    @Override
    public void onFavoriteToggled(EpisodeItem item) {
        viewModel.toggleFavorite(item);
    }

    private void render(EpisodeListUiState state) {
        if (binding == null || state == null) {
            return;
        }
        adapter.submitList(state.getItems());
        binding.loadingMore.setVisibility(state.isLoadingMore() ? View.VISIBLE : View.GONE);
        boolean empty = state.getEmptyState() != EpisodeEmptyState.NONE;
        binding.emptyMessage.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.episodeList.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            binding.emptyMessage.setText(emptyMessage(state.getEmptyState()));
        }
    }

    private String emptyMessage(EpisodeEmptyState state) {
        switch (state) {
            case NO_RESULTS:
                return getString(R.string.feature_episodes_empty_results);
            case NO_CATEGORY:
                return getString(R.string.feature_episodes_empty_category);
            case NO_FAVORITES:
                return getString(R.string.feature_episodes_empty_favorites);
            default:
                return getString(R.string.feature_episodes_empty);
        }
    }

    private void renderCategories(List<Category> categories) {
        if (binding == null || categories == null) {
            return;
        }
        StringBuilder signature = new StringBuilder();
        for (Category category : categories) {
            signature.append(category.name).append(':').append(category.feedCount).append(';');
        }
        if (signature.toString().equals(renderedCategorySignature)) {
            return;
        }
        renderedCategorySignature = signature.toString();
        binding.categoryChips.removeAllViews();
        addCategoryChip(getString(R.string.feature_episodes_category_all), null);
        for (Category category : categories) {
            addCategoryChip(category.name + " (" + category.feedCount + ")", category.name);
        }
    }

    private void addCategoryChip(String label, String category) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(category == null);
        chip.setOnClickListener(v -> viewModel.selectCategory(category));
        binding.categoryChips.addView(chip);
    }
}
