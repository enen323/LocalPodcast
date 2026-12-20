package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.Feed;
import com.localpodcast.feature.episodes.databinding.FragmentFeedDetailBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 节目详情页：订阅信息、剧集分页列表、状态筛选、刷新与取消订阅。
 */
@AndroidEntryPoint
public class FeedDetailFragment extends EpisodeListFragment {

    /** 订阅 id 参数名。 */
    public static final String ARG_FEED_ID = "feedId";

    private FragmentFeedDetailBinding binding;
    private FeedDetailViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFeedDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupList(binding.episodeList);

        viewModel = new ViewModelProvider(this).get(FeedDetailViewModel.class);
        long feedId = getArguments() == null ? 0L : getArguments().getLong(ARG_FEED_ID, 0L);
        viewModel.setFeedId(feedId);

        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getFeed().observe(getViewLifecycleOwner(), this::renderFeed);
        viewModel.getRefreshing().observe(getViewLifecycleOwner(), refreshing -> {
            if (binding != null) {
                binding.swipeRefresh.setRefreshing(Boolean.TRUE.equals(refreshing));
            }
        });
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getUnsubscribed().observe(getViewLifecycleOwner(), event -> {
            Long id = event == null ? null : event.consume();
            if (id != null) {
                if (binding != null) {
                    Snackbar.make(binding.getRoot(), R.string.feature_episodes_unsubscribed,
                            Snackbar.LENGTH_LONG).show();
                }
                Navigation.findNavController(requireView()).popBackStack();
            }
        });

        binding.swipeRefresh.setOnRefreshListener(() -> viewModel.refreshFeed());
        binding.unsubscribeButton.setOnClickListener(v -> confirmUnsubscribe());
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
        boolean empty = state.getEmptyState() == EpisodeEmptyState.NO_EPISODES;
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.episodeList.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void renderFeed(Feed feed) {
        if (binding == null || feed == null) {
            return;
        }
        binding.feedTitle.setText(feed.title == null ? "" : feed.title);
        binding.feedDescription.setText(feed.description == null ? "" : feed.description);
        binding.feedCategories.setText(feed.categories.isEmpty()
                ? getString(R.string.feature_episodes_uncategorized)
                : String.join(" / ", feed.categories));
        Glide.with(binding.feedCover)
                .load(feed.imageUrl)
                .placeholder(R.drawable.ic_feed_placeholder)
                .error(R.drawable.ic_feed_placeholder)
                .into(binding.feedCover);
    }

    private void confirmUnsubscribe() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_episodes_unsubscribe_title)
                .setMessage(R.string.feature_episodes_unsubscribe_message)
                .setNegativeButton(R.string.feature_episodes_cancel, null)
                .setPositiveButton(R.string.feature_episodes_unsubscribe,
                        (dialog, which) -> viewModel.unsubscribe())
                .show();
    }
}
