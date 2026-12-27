package com.localpodcast.feature.knowledge;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.core.content.ContextCompat;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.feature.knowledge.databinding.FragmentKnowledgeCardBinding;

import java.util.ArrayList;
import java.util.List;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 播客知识卡片页：摘要、关键词、人物、书籍、链接与可跳转的自动章节。
 */
@AndroidEntryPoint
public class KnowledgeCardFragment extends Fragment {

    /** 剧集 id 参数名。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    private FragmentKnowledgeCardBinding binding;
    private KnowledgeCardViewModel viewModel;
    private KnowledgeChapterAdapter chapterAdapter;
    private ActivityResultLauncher<String[]> transcriptPicker;
    private long episodeId;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        transcriptPicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null && viewModel != null) {
                        viewModel.importTranscript(uri);
                    }
                });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentKnowledgeCardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(KnowledgeCardViewModel.class);
        episodeId = getArguments() == null ? 0L : getArguments().getLong(ARG_EPISODE_ID, 0L);

        chapterAdapter = new KnowledgeChapterAdapter(this::onChapterClicked);
        binding.chaptersRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.chaptersRecycler.setAdapter(chapterAdapter);

        binding.regenerateButton.setOnClickListener(v -> viewModel.load(episodeId, true));
        binding.importTranscriptButton.setOnClickListener(v ->
                transcriptPicker.launch(new String[]{"text/plain", "text/vtt",
                        "application/x-subrip", "*/*"}));
        binding.fetchTranscriptButton.setOnClickListener(v -> viewModel.fetchRemoteTranscript());
        binding.askEpisodeButton.setOnClickListener(v -> {
            AppNavigator navigator = NavigationTarget.from(requireActivity());
            if (navigator != null) {
                navigator.openKnowledgeAsk(episodeId);
            }
        });

        viewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                binding.loading.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));
        viewModel.getCard().observe(getViewLifecycleOwner(), this::render);
        viewModel.getMessages().observe(getViewLifecycleOwner(), event -> {
            String message = event == null ? null : event.consume();
            if (message != null && binding != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getSeekRequests().observe(getViewLifecycleOwner(), event -> {
            Long startMs = event == null ? null : event.consume();
            if (startMs != null) {
                playFrom(startMs);
            }
        });
        viewModel.load(episodeId, false);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void render(KnowledgeCard card) {
        if (binding == null) {
            return;
        }
        boolean empty = card == null;
        binding.emptyText.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.cardContent.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            return;
        }
        binding.cardTitle.setText(card.getEpisodeTitle());
        binding.cardSource.setText(card.hasTranscript()
                ? R.string.feature_knowledge_source_transcript
                : R.string.feature_knowledge_source_shownotes);
        binding.summaryText.setText(card.getSummary());
        renderKeywords(card.getKeywords());
        binding.personsText.setText(join(card.getPersons()));
        binding.booksText.setText(joinBooks(card.getBooks()));
        renderLinks(card.getLinks());
        chapterAdapter.submit(card.getChapters());
        binding.chaptersTitle.setVisibility(card.getChapters().isEmpty() ? View.GONE : View.VISIBLE);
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

    private void confirmOpenLink(String url) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.feature_knowledge_open_link_title)
                .setMessage(url)
                .setNegativeButton(R.string.feature_knowledge_cancel, null)
                .setPositiveButton(R.string.feature_knowledge_open_link, (dialog, which) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (RuntimeException e) {
                        if (binding != null) {
                            Snackbar.make(binding.getRoot(), R.string.feature_knowledge_link_failed,
                                    Snackbar.LENGTH_LONG).show();
                        }
                    }
                })
                .show();
    }

    private void onChapterClicked(KnowledgeChapter chapter) {
        playFrom(chapter.getStartMs());
    }

    private void playFrom(long startMs) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisodeFrom(episodeId, startMs);
        }
    }

    private static String join(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join("、", values);
    }

    private static String joinBooks(List<String> books) {
        if (books == null || books.isEmpty()) {
            return "";
        }
        List<String> decorated = new ArrayList<>(books.size());
        for (String book : books) {
            decorated.add("《" + book + "》");
        }
        return String.join("、", decorated);
    }
}
