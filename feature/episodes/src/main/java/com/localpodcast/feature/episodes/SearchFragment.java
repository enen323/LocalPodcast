package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.feature.episodes.databinding.FragmentSearchBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 搜索页：输入防抖 300 毫秒后查询，结果分页加载。
 */
@AndroidEntryPoint
public class SearchFragment extends EpisodeListFragment {

    private FragmentSearchBinding binding;
    private SearchViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupList(binding.searchList);

        viewModel = new ViewModelProvider(this).get(SearchViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);

        binding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                viewModel.onKeywordChanged(s == null ? "" : s.toString());
            }
        });
        binding.clearButton.setOnClickListener(v -> {
            binding.searchInput.setText("");
            viewModel.clearKeyword();
        });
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
        boolean empty = state.getEmptyState() == EpisodeEmptyState.NO_RESULTS;
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.searchList.setVisibility(empty ? View.GONE : View.VISIBLE);
    }
}
