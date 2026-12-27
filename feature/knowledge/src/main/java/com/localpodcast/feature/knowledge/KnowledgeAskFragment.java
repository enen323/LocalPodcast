package com.localpodcast.feature.knowledge;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.localpodcast.core.common.navigation.AppNavigator;
import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.core.navigation.NavigationTarget;
import com.localpodcast.feature.knowledge.databinding.FragmentKnowledgeAskBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * 播客问答页：对单期或整个本地播客库提问，回答附带可点击跳转的时间戳引用。
 */
@AndroidEntryPoint
public class KnowledgeAskFragment extends Fragment {

    /** 剧集 id 参数名；0 表示全库提问。 */
    public static final String ARG_EPISODE_ID = "episodeId";

    private FragmentKnowledgeAskBinding binding;
    private KnowledgeAskViewModel viewModel;
    private AnswerCitationAdapter citationAdapter;
    private long episodeId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentKnowledgeAskBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(KnowledgeAskViewModel.class);
        episodeId = getArguments() == null ? 0L : getArguments().getLong(ARG_EPISODE_ID, 0L);

        citationAdapter = new AnswerCitationAdapter(this::onCitationClicked);
        binding.citationsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.citationsRecycler.setAdapter(citationAdapter);

        if (episodeId > 0L) {
            binding.chipScopeEpisode.setVisibility(View.VISIBLE);
            binding.chipScopeEpisode.setChecked(true);
            binding.chipScopeLibrary.setChecked(false);
        } else {
            binding.chipScopeEpisode.setVisibility(View.GONE);
            binding.chipScopeLibrary.setChecked(true);
        }

        binding.askButton.setOnClickListener(v -> submitQuestion());
        binding.suggestBooks.setOnClickListener(v -> askSuggestion(binding.suggestBooks.getText()));
        binding.suggestOpinion.setOnClickListener(v -> askSuggestion(binding.suggestOpinion.getText()));
        binding.suggestSummary.setOnClickListener(v -> askSuggestion(binding.suggestSummary.getText()));

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getSeekRequests().observe(getViewLifecycleOwner(), event -> {
            AnswerCitation citation = event == null ? null : event.consume();
            if (citation != null) {
                onCitationClicked(citation);
            }
        });
        viewModel.load(episodeId);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void render(KnowledgeAskUiState state) {
        if (binding == null || state == null) {
            return;
        }
        binding.loading.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        binding.indexedHint.setText(getString(R.string.feature_knowledge_indexed_hint,
                state.getIndexedCount()));
        binding.answerText.setText(state.getAnswer());
        boolean hasCitations = !state.getCitations().isEmpty();
        binding.citationsTitle.setVisibility(hasCitations ? View.VISIBLE : View.GONE);
        citationAdapter.submit(state.getCitations());
    }

    private void submitQuestion() {
        if (binding == null) {
            return;
        }
        String question = binding.questionInput.getText().toString().trim();
        if (question.isEmpty()) {
            return;
        }
        boolean libraryScope = binding.chipScopeLibrary.isChecked();
        viewModel.ask(question, libraryScope);
    }

    private void askSuggestion(CharSequence text) {
        if (binding == null || text == null) {
            return;
        }
        binding.questionInput.setText(text);
        submitQuestion();
    }

    /** 点击时间戳引用：跳转到对应剧集的播放位置。 */
    private void onCitationClicked(AnswerCitation citation) {
        AppNavigator navigator = NavigationTarget.from(requireActivity());
        if (navigator != null) {
            navigator.playEpisodeFrom(citation.getEpisodeId(), citation.getStartMs());
        }
    }
}
