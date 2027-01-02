package com.localpodcast.feature.episodes;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.common.text.DurationText;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.feature.episodes.databinding.FragmentEpisodeDetailBinding;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 剧集详情页：剧集信息、播放进度、下载状态与本期知识卡片。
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

        binding.favoriteButton.setOnClickListener(v -> viewModel.toggleFavorite());
        binding.playButton.setOnClickListener(v -> playEpisode());
        binding.enqueueButton.setOnClickListener(v -> enqueueEpisode());
        binding.downloadButton.setOnClickListener(v -> onDownloadClicked());
        binding.knowledgeAskButton.setOnClickListener(v -> openKnowledgeAsk());
        binding.transcriptButton.setOnClickListener(v -> openTranscript());
        binding.notesButton.setOnClickListener(v -> openNotes());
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

        renderKnowledgeCard(state.getKnowledgeCard());
    }

    /** 展示知识卡片内容：摘要、关键词、人物、书籍、链接与自动章节。 */
    private void renderKnowledgeCard(KnowledgeCard card) {
        boolean empty = card == null;
        binding.cardEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.cardContent.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            return;
        }
        binding.cardSource.setText(card.hasTranscript()
                ? R.string.feature_episodes_card_source_transcript
                : R.string.feature_episodes_card_source_shownotes);

        boolean hasSummary = !card.getSummary().isEmpty();
        binding.summaryTitle.setVisibility(hasSummary ? View.VISIBLE : View.GONE);
        binding.summaryText.setVisibility(hasSummary ? View.VISIBLE : View.GONE);
        binding.summaryText.setText(card.getSummary());

        boolean hasKeywords = !card.getKeywords().isEmpty();
        binding.keywordsTitle.setVisibility(hasKeywords ? View.VISIBLE : View.GONE);
        binding.keywordsGroup.setVisibility(hasKeywords ? View.VISIBLE : View.GONE);
        renderKeywords(card.getKeywords());

        boolean hasPersons = !card.getPersons().isEmpty();
        binding.personsTitle.setVisibility(hasPersons ? View.VISIBLE : View.GONE);
        binding.personsText.setVisibility(hasPersons ? View.VISIBLE : View.GONE);
        binding.personsText.setText(join(card.getPersons()));

        boolean hasBooks = !card.getBooks().isEmpty();
        binding.booksTitle.setVisibility(hasBooks ? View.VISIBLE : View.GONE);
        binding.booksText.setVisibility(hasBooks ? View.VISIBLE : View.GONE);
        binding.booksText.setText(joinBooks(card.getBooks()));

        boolean hasLinks = !card.getLinks().isEmpty();
        binding.linksTitle.setVisibility(hasLinks ? View.VISIBLE : View.GONE);
        binding.linksContainer.setVisibility(hasLinks ? View.VISIBLE : View.GONE);
        renderLinks(card.getLinks());

        boolean hasChapters = !card.getChapters().isEmpty();
        binding.chaptersTitle.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
        binding.chaptersContainer.setVisibility(hasChapters ? View.VISIBLE : View.GONE);
        renderChapters(card.getChapters());
    }

    private void renderKeywords(List<String> keywords) {
        binding.keywordsGroup.removeAllViews();
        for (String keyword : keywords) {
            Chip chip = new Chip(requireContext());
            chip.setText(keyword);
            binding.keywordsGroup.addView(chip);
        }
    }

    private void renderLinks(List<KnowledgeLink> links) {
        binding.linksContainer.removeAllViews();
        for (KnowledgeLink link : links) {
            TextView view = new TextView(requireContext());
            view.setText(link.getUrl());
            view.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            view.setTextColor(ContextCompat.getColor(requireContext(),
                    com.google.android.material.R.color.design_default_color_primary));
            view.setPadding(0, 4, 0, 4);
            view.setOnClickListener(v -> confirmOpenLink(link.getUrl()));
            binding.linksContainer.addView(view);
        }
    }

    private void renderChapters(List<KnowledgeChapter> chapters) {
        binding.chaptersContainer.removeAllViews();
        for (KnowledgeChapter chapter : chapters) {
            TextView view = new TextView(requireContext());
            view.setText(DurationText.formatShort(chapter.getStartMs()) + "  " + chapter.getTitle());
            view.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            view.setPadding(0, 6, 0, 6);
            view.setOnClickListener(v -> playFrom(chapter.getStartMs()));
            binding.chaptersContainer.addView(view);
        }
    }

    private void playFrom(long startMs) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisodeFrom(episodeId, startMs);
        }
    }

    private static String join(List<String> values) {
        return String.join("、", values);
    }

    private static String joinBooks(List<String> books) {
        List<String> decorated = new ArrayList<>(books.size());
        for (String book : books) {
            decorated.add("《" + book + "》");
        }
        return String.join("、", decorated);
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

    /** 对本期转写提问。 */
    private void openKnowledgeAsk() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openKnowledgeAsk(episodeId);
        }
    }

    /** 打开本期完整文字稿页。 */
    private void openTranscript() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openTranscript(episodeId);
        }
    }

    /** 打开本期笔记、书签与标签页。 */
    private void openNotes() {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.openEpisodeNotes(episodeId);
        }
    }

    /** 知识卡片中的外部链接：确认后交给外部浏览器。 */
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
