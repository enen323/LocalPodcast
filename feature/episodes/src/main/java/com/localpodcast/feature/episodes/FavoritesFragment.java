package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.feature.episodes.databinding.FragmentFavoritesBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 收藏页：按发布时间倒序展示全部收藏剧集，可取消收藏或进入详情。
 */
@AndroidEntryPoint
public class FavoritesFragment extends EpisodeListFragment {

    private FragmentFavoritesBinding binding;
    private FavoritesViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFavoritesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupList(binding.favoriteList);

        viewModel = new ViewModelProvider(this).get(FavoritesViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);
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
        boolean empty = state.getEmptyState() == EpisodeEmptyState.NO_FAVORITES;
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.favoriteList.setVisibility(empty ? View.GONE : View.VISIBLE);
    }
}
