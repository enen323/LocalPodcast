package com.localpodcast.feature.episodes;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.core.parser.shownotes.ShownotesCleaner;
import com.localpodcast.feature.episodes.databinding.FragmentEpisodeDetailBinding;

import java.text.DateFormat;
import java.util.Date;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 剧集详情页：剧集信息、播放进度、下载状态与清洗后的 shownotes。
 */
@AndroidEntryPoint
public class EpisodeDetailFragment extends Fragment {

    /** 剧集 id 参数名。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    private FragmentEpisodeDetailBinding binding;
    private EpisodeDetailViewModel viewModel;
    private long episodeId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEpisodeDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(EpisodeDetailViewModel.class);

        episodeId = getArguments() == null ? 0L : getArguments().getLong(ARG_EPISODE_ID, 0L);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getSeekRequests().observe(getViewLifecycleOwner(), event -> {
            Long position = event == null ? null : event.consume();
            if (position != null) {
                AppNavigator navigator = NavigationTarget.from(requireActivity());
                if (navigator != null) {
                    navigator.openPlayer(episodeId, position);
                }
            }
        });

        binding.favoriteButton.setOnClickListener(v -> viewModel.toggleFavorite());
        binding.playButton.setOnClickListener(v -> playEpisode());
        binding.enqueueButton.setOnClickListener(v -> enqueueEpisode());
        binding.downloadButton.setOnClickListener(v -> onDownloadClicked());
        binding.resetProgressButton.setOnClickListener(v -> onResetProgressClicked());
        binding.knowledgeCardButton.setOnClickListener(v -> openKnowledgeCard());
        binding.knowledgeAskButton.setOnClickListener(v -> openKnowledgeAsk());
        viewModel.load(episodeId);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void render(EpisodeDetailUiState state) {
        if (binding == null || state == null) {
            return;
        }
        binding.progressBar.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        if (state.isMissing()) {
            binding.missingState.setVisibility(View.VISIBLE);
            binding.content.setVisibility(View.GONE);
            return;
        }
        binding.missingState.setVisibility(View.GONE);
        binding.content.setVisibility(View.VISIBLE);

        binding.title.setText(state.getTitle() == null ? "" : state.getTitle());
        binding.feedTitle.setText(state.getFeedTitle() == null ? "" : state.getFeedTitle());
        binding.published.setText(formatDate(state.getPublishedAt()));
        binding.duration.setText(DurationText.formatLong(state.getDurationMs()));
        binding.size.setText(DurationText.formatSize(state.getSizeBytes()));
        binding.downloadState.setText(downloadLabel(state));
        binding.downloadButton.setText(downloadActionLabel(state));
        binding.progress.setProgress(state.getProgressPercent());
        binding.progressText.setText(getString(R.string.feature_episodes_progress,
                state.getProgressPercent()));
        binding.favoriteButton.setImageResource(state.isFavorite()
                ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        binding.videoBadge.setVisibility(state.isVideo() ? View.VISIBLE : View.GONE);
        binding.chaptersButton.setVisibility(state.hasChapters() ? View.VISIBLE : View.GONE);
        binding.transcriptButton.setVisibility(state.hasTranscript() ? View.VISIBLE : View.GONE);

        boolean hasShownotes = state.getShownotes() != null && !state.getShownotes().isEmpty();
        binding.shownotesEmpty.setVisibility(hasShownotes ? View.GONE : View.VISIBLE);
        binding.shownotes.setVisibility(hasShownotes ? View.VISIBLE : View.GONE);
        if (hasShownotes) {
            binding.shownotes.setContent(state.getShownotes(), this::handleLink);
        } else {
            binding.shownotes.clearContent();
        }
    }

    private String downloadLabel(EpisodeDetailUiState state) {
        if (state.isDownloaded()) {
            return getString(R.string.feature_episodes_downloaded);
        }
        DownloadState downloadState = state.getDownloadState();
        if (downloadState == null) {
            return getString(R.string.feature_episodes_not_downloaded);
        }
        switch (downloadState) {
            case DOWNLOADING:
                return getString(R.string.feature_episodes_downloading);
            case QUEUED:
                return getString(R.string.feature_episodes_queued);
            case PAUSED:
                return getString(R.string.feature_episodes_paused);
            case FAILED:
                return getString(R.string.feature_episodes_download_failed);
            default:
                return getString(R.string.feature_episodes_not_downloaded);
        }
    }

    /** 下载按钮文案：反映点击后将执行的动作。 */
    private String downloadActionLabel(EpisodeDetailUiState state) {
        DownloadState downloadState = state.getDownloadState();
        if (downloadState == null) {
            return getString(R.string.feature_episodes_download_action);
        }
        switch (downloadState) {
            case QUEUED:
                return getString(R.string.feature_episodes_download_cancel);
            case DOWNLOADING:
                return getString(R.string.feature_episodes_download_pause);
            case PAUSED:
                return getString(R.string.feature_episodes_download_resume);
            case FAILED:
                return getString(R.string.feature_episodes_download_retry);
            case COMPLETED:
            default:
                return getString(R.string.feature_episodes_download_delete);
        }
    }

    /** 下载操作：删除已完成的下载时若正在播放则先确认。 */
    private void onDownloadClicked() {
        EpisodeDetailUiState current = viewModel.getState().getValue();
        if (current != null && current.isDownloaded() && viewModel.isCurrentlyPlaying()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.feature_episodes_delete_download_confirm_title)
                    .setMessage(R.string.feature_episodes_delete_download_confirm_message)
                    .setNegativeButton(R.string.feature_episodes_cancel, null)
                    .setPositiveButton(R.string.feature_episodes_delete_download_confirm,
                            (dialog, which) -> viewModel.toggleDownload())
                    .show();
            return;
        }
        viewModel.toggleDownload();
    }

    /** 重置进度：进度归零并标记为未完成，剧集会重新出现在未听列表中。 */
    private void onResetProgressClicked() {
        viewModel.resetProgress();
        if (binding != null) {
            Snackbar.make(binding.getRoot(), R.string.feature_episodes_reset_progress_done,
                    Snackbar.LENGTH_LONG).show();
        }
    }

    private String formatDate(Long published) {
        if (published == null || published <= 0L) {
            return "";
        }
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(published));
    }

    /** 立即播放：替换队列并播放该剧集，然后进入播放器页。 */
    private void playEpisode() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisode(episodeId);
        }
    }

    /** 加入播放队列末尾。 */
    private void enqueueEpisode() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.enqueueEpisode(episodeId);
        }
        if (binding != null) {
            Snackbar.make(binding.getRoot(), R.string.feature_episodes_enqueued,
                    Snackbar.LENGTH_SHORT).show();
        }
    }

    /** 打开本期知识卡片（摘要、自动章节与实体）。 */
    private void openKnowledgeCard() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openKnowledgeCard(episodeId);
        }
    }

    /** 对本期转写提问。 */
    private void openKnowledgeAsk() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openKnowledgeAsk(episodeId);
        }
    }

    /**
     * 链接点击：时间戳链接跳转到对应播放位置，普通链接确认后交给外部浏览器。
     */
    private boolean handleLink(String url) {
        Long position = ShownotesCleaner.parseTimestampUri(url);
        if (position != null) {
            viewModel.onTimestampLink(position);
            return true;
        }
        confirmOpenLink(url);
        return true;
    }

    private void confirmOpenLink(String url) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_episodes_open_link_title)
                .setMessage(url)
                .setNegativeButton(R.string.feature_episodes_cancel, null)
                .setPositiveButton(R.string.feature_episodes_open_link,
                        (dialog, which) -> openExternal(url))
                .show();
    }

    private void openExternal(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (RuntimeException e) {
            if (binding != null) {
                Snackbar.make(binding.getRoot(), R.string.feature_episodes_open_link_failed,
                        Snackbar.LENGTH_LONG).show();
            }
        }
    }
}
