package com.localpodcast.feature.subscriptions;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.InboxItem;
import com.localpodcast.feature.subscriptions.databinding.FragmentInboxBinding;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 新节目收件箱：聚合所有订阅的新更新，支持分类筛选、已读归档、撤销与下拉刷新。
 */
@AndroidEntryPoint
public class InboxFragment extends Fragment implements InboxAdapter.Listener {

    private FragmentInboxBinding binding;
    private InboxViewModel viewModel;
    private InboxAdapter adapter;
    private String renderedCategorySignature = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentInboxBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new InboxAdapter(this);
        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        binding.inboxList.setLayoutManager(layoutManager);
        binding.inboxList.setAdapter(adapter);
        binding.inboxList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 0 && layoutManager.findLastVisibleItemPosition() >= adapter.getItemCount() - 3) {
                    viewModel.loadMore();
                }
            }
        });

        viewModel = new ViewModelProvider(this).get(InboxViewModel.class);
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });

        binding.swipeRefresh.setOnRefreshListener(() -> viewModel.refreshAll());
        binding.markAllRead.setOnClickListener(v -> viewModel.archiveAll());
    }

    @Override
    public void onDestroyView() {
        binding = null;
        renderedCategorySignature = "";
        super.onDestroyView();
    }

    @Override
    public void onItemClicked(InboxItem item) {
        AppNavigator navigator = getNavigator();
        if (navigator != null) {
            navigator.openEpisodeDetail(item.getEpisodeId());
        }
    }

    @Override
    public void onPlayClicked(InboxItem item) {
        AppNavigator navigator = getNavigator();
        if (navigator != null) {
            navigator.playEpisode(item.getEpisodeId());
        }
    }

    @Override
    public void onArchiveClicked(InboxItem item) {
        viewModel.archive(item.getEpisodeId());
        if (binding != null) {
            Snackbar.make(binding.getRoot(), R.string.feature_inbox_archived, Snackbar.LENGTH_LONG)
                    .setAction(R.string.feature_inbox_undo,
                            v -> viewModel.restore(item.getEpisodeId()))
                    .show();
        }
    }

    private void render(InboxUiState state) {
        if (binding == null || state == null) {
            return;
        }
        binding.swipeRefresh.setRefreshing(state.isRefreshing());
        binding.unreadCount.setText(getString(R.string.feature_inbox_unread_count, state.getUnreadCount()));
        binding.markAllRead.setEnabled(state.getUnreadCount() > 0);
        adapter.submitList(new ArrayList<>(state.getItems()));

        boolean empty = state.isEmpty();
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.inboxList.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            if (state.isFiltered()) {
                binding.emptyTitle.setText(R.string.feature_inbox_empty_filtered);
                binding.emptyMessage.setText("");
            } else {
                binding.emptyTitle.setText(R.string.feature_inbox_empty_title);
                binding.emptyMessage.setText(R.string.feature_inbox_empty_message);
            }
        }
        renderCategories(state);
    }

    private void renderCategories(InboxUiState state) {
        StringBuilder signature = new StringBuilder();
        for (Category category : state.getCategories()) {
            signature.append(category.name).append(':').append(category.feedCount).append(';');
        }
        signature.append('|').append(state.getSelectedCategory());
        if (signature.toString().equals(renderedCategorySignature)) {
            return;
        }
        renderedCategorySignature = signature.toString();
        binding.categoryChips.removeAllViews();
        addCategoryChip(getString(R.string.feature_subscriptions_category_all), null,
                state.getSelectedCategory() == null);
        for (Category category : state.getCategories()) {
            addCategoryChip(category.name + " (" + category.feedCount + ")", category.name,
                    category.name.equals(state.getSelectedCategory()));
        }
    }

    private void addCategoryChip(String label, String category, boolean checked) {
        Chip chip = new Chip(requireContext());
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setOnClickListener(v -> viewModel.selectCategory(category));
        binding.categoryChips.addView(chip);
    }

    private AppNavigator getNavigator() {
        if (getActivity() instanceof AppNavigator) {
            return (AppNavigator) getActivity();
        }
        return null;
    }
}
