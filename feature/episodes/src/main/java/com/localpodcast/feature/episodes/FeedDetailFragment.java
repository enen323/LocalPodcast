package com.localpodcast.feature.episodes;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.CategoryTag;
import com.localpodcast.core.model.FeedHealth;
import com.localpodcast.core.model.FeedSource;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.Feed;
import com.localpodcast.feature.episodes.databinding.DialogEditCategoriesBinding;
import com.localpodcast.feature.episodes.databinding.DialogManageSourcesBinding;
import com.localpodcast.feature.episodes.databinding.FragmentFeedDetailBinding;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
        binding.downloadAllButton.setOnClickListener(v -> viewModel.downloadAll());
        binding.autoDownloadSwitch.setOnCheckedChangeListener((button, checked) ->
                viewModel.setAutoDownloadEnabled(checked));
        binding.autoDownloadLimitButton.setOnClickListener(v -> showAutoDownloadLimitDialog());
        binding.editCategoriesButton.setOnClickListener(v -> showEditCategoriesDialog());
        binding.healthRetryButton.setOnClickListener(v -> viewModel.refreshFeed());
        binding.manageSourcesButton.setOnClickListener(v -> showManageSourcesDialog());
        binding.notifySwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) {
                viewModel.setNotifyEnabled(false);
                return;
            }
            AppNavigator navigator = getActivity() instanceof AppNavigator
                    ? (AppNavigator) getActivity() : null;
            if (navigator != null) {
                navigator.requestNotificationPermission(
                        () -> viewModel.setNotifyEnabled(true));
            } else {
                viewModel.setNotifyEnabled(true);
            }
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
        if (binding.autoDownloadSwitch.isChecked() != feed.autoDownloadEnabled) {
            binding.autoDownloadSwitch.setChecked(feed.autoDownloadEnabled);
        }
        binding.autoDownloadLimitButton.setText(String.valueOf(feed.autoDownloadLimit));
        if (binding.notifySwitch.isChecked() != feed.notifyEnabled) {
            binding.notifySwitch.setChecked(feed.notifyEnabled);
        }
        boolean unhealthy = feed.consecutiveFailures > 0
                || (feed.lastError != null && !feed.lastError.isEmpty());
        binding.healthContainer.setVisibility(unhealthy ? View.VISIBLE : View.GONE);
        if (unhealthy) {
            binding.healthStatus.setText(healthText(feed));
        }
        Glide.with(binding.feedCover)
                .load(feed.imageUrl)
                .placeholder(R.drawable.ic_feed_placeholder)
                .error(R.drawable.ic_feed_placeholder)
                .into(binding.feedCover);
    }

    private String healthText(Feed feed) {
        FeedHealth.Status status = FeedHealth.statusOf(feed.consecutiveFailures);
        String title;
        switch (status) {
            case BROKEN:
                title = getString(R.string.feature_episodes_health_broken);
                break;
            case DEGRADED:
                title = getString(R.string.feature_episodes_health_degraded,
                        feed.consecutiveFailures);
                break;
            default:
                title = getString(R.string.feature_episodes_health_healthy);
                break;
        }
        String category = "";
        if (feed.lastErrorType != null && !feed.lastErrorType.isEmpty()) {
            try {
                category = FeedHealth.label(FeedHealth.ErrorCategory.valueOf(feed.lastErrorType));
            } catch (IllegalArgumentException ignored) {
                // 未知错误类型忽略诊断文案
            }
        }
        StringBuilder text = new StringBuilder(title);
        if (!category.isEmpty()) {
            text.append(" · ").append(category);
        }
        if (feed.lastError != null && !feed.lastError.isEmpty()) {
            text.append('\n').append(feed.lastError);
        }
        if (feed.lastSuccessAt != null) {
            text.append('\n').append(getString(R.string.feature_episodes_last_success,
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(new java.util.Date(feed.lastSuccessAt))));
        }
        return text.toString();
    }

    /** 订阅源管理：列出主/备源及状态，支持添加、设为主源、测试与删除。 */
    private void showManageSourcesDialog() {
        DialogManageSourcesBinding dialogBinding = DialogManageSourcesBinding.inflate(
                LayoutInflater.from(requireContext()));
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_episodes_manage_sources)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.feature_episodes_close, null)
                .create();
        dialog.setOnDismissListener(d ->
                viewModel.observeSources().removeObservers(getViewLifecycleOwner()));
        dialogBinding.addSourceButton.setOnClickListener(v -> {
            String url = dialogBinding.sourceUrlInput.getText() == null
                    ? "" : dialogBinding.sourceUrlInput.getText().toString().trim();
            if (!url.isEmpty()) {
                viewModel.addSource(url);
                dialogBinding.sourceUrlInput.setText("");
            }
        });
        viewModel.observeSources().observe(getViewLifecycleOwner(),
                sources -> renderSourceRows(dialogBinding.sourceRows,
                        sources == null ? java.util.Collections.emptyList() : sources));
        dialog.show();
    }

    private void renderSourceRows(LinearLayout rows, List<FeedSource> sources) {
        rows.removeAllViews();
        for (FeedSource source : sources) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, 8, 0, 8);
            TextView label = new TextView(requireContext());
            String role = FeedSource.STATUS_ACTIVE.equals(source.status)
                    ? getString(R.string.feature_episodes_source_primary)
                    : FeedSource.STATUS_BROKEN.equals(source.status)
                            ? getString(R.string.feature_episodes_source_broken)
                            : getString(R.string.feature_episodes_source_standby);
            label.setText(role + "：" + source.url
                    + (source.lastError == null ? "" : "\n" + source.lastError));
            label.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
            row.addView(label);

            LinearLayout buttons = new LinearLayout(requireContext());
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            if (!source.isPrimary()) {
                buttons.addView(sourceButton(R.string.feature_episodes_set_primary,
                        v -> viewModel.setPrimarySource(source.id)));
                buttons.addView(sourceButton(R.string.feature_episodes_remove_source,
                        v -> viewModel.removeSource(source.id)));
            }
            buttons.addView(sourceButton(R.string.feature_episodes_test_source,
                    v -> viewModel.testSource(source.id)));
            row.addView(buttons);
            rows.addView(row);
        }
    }

    private Button sourceButton(int textRes, View.OnClickListener listener) {
        Button button = new Button(requireContext());
        button.setText(textRes);
        button.setMinWidth(0);
        button.setPadding(8, 0, 8, 0);
        button.setOnClickListener(listener);
        return button;
    }

    /** 分类编辑：多选分类标签并展示来源，支持新建自定义分类。 */
    private void showEditCategoriesDialog() {
        DialogEditCategoriesBinding dialogBinding = DialogEditCategoriesBinding.inflate(
                LayoutInflater.from(requireContext()));
        List<CategoryTag> tags = viewModel.getCategoryTags();
        List<String> customNames = viewModel.observeCustomCategories().getValue();
        Set<String> userSelected = new LinkedHashSet<>();

        Set<String> shown = new LinkedHashSet<>();
        for (CategoryTag tag : tags) {
            shown.add(tag.getName());
            if (tag.isUser()) {
                userSelected.add(tag.getName());
            }
            addCategoryChip(dialogBinding, tag.getName(), tag.isUser(), userSelected);
        }
        if (customNames != null) {
            for (String name : customNames) {
                if (!shown.contains(name)) {
                    shown.add(name);
                    addCategoryChip(dialogBinding, name, false, userSelected);
                }
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_episodes_edit_categories)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.feature_episodes_cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String newName = dialogBinding.newCategoryInput.getText() == null
                            ? "" : dialogBinding.newCategoryInput.getText().toString().trim();
                    if (!newName.isEmpty()) {
                        userSelected.add(newName);
                        viewModel.createCustomCategory(newName);
                    }
                    viewModel.setUserCategories(new ArrayList<>(userSelected));
                })
                .show();
    }

    private void addCategoryChip(DialogEditCategoriesBinding dialogBinding, String name,
                                 boolean userOwned, Set<String> userSelected) {
        Chip chip = new Chip(requireContext());
        chip.setText(name + "（" + getString(userOwned
                ? R.string.feature_episodes_category_source_user
                : R.string.feature_episodes_category_source_feed) + "）");
        chip.setCheckable(true);
        chip.setChecked(userOwned);
        chip.setOnClickListener(v -> {
            if (chip.isChecked()) {
                userSelected.add(name);
            } else {
                userSelected.remove(name);
            }
        });
        dialogBinding.tagChips.addView(chip);
    }

    /** 选择自动下载保留的最近条数。 */
    private void showAutoDownloadLimitDialog() {
        CharSequence[] labels = {"1 条", "3 条", "5 条", "10 条"};
        int[] values = {1, 3, 5, 10};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_episodes_auto_download)
                .setItems(labels, (dialog, which) -> viewModel.setAutoDownloadLimit(values[which]))
                .setNegativeButton(R.string.feature_episodes_cancel, null)
                .show();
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
