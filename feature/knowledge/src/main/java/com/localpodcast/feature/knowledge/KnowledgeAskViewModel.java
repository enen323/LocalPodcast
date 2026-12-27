package com.localpodcast.feature.knowledge;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 播客问答 ViewModel：单期 / 全库本地检索与时间戳跳转。
 */
@HiltViewModel
public class KnowledgeAskViewModel extends ViewModel {

    private final KnowledgeRepository knowledgeRepository;
    private final EpisodeRepository episodeRepository;
    private final TaskRunner taskRunner;

    private final MutableLiveData<KnowledgeAskUiState> state = new MutableLiveData<>();
    private final MutableLiveData<Event<AnswerCitation>> seekRequests = new MutableLiveData<>();

    private long episodeId;

    @Inject
    public KnowledgeAskViewModel(KnowledgeRepository knowledgeRepository,
                                 EpisodeRepository episodeRepository,
                                 TaskRunner taskRunner) {
        this.knowledgeRepository = knowledgeRepository;
        this.episodeRepository = episodeRepository;
        this.taskRunner = taskRunner;
    }

    public LiveData<KnowledgeAskUiState> getState() {
        return state;
    }

    public LiveData<Event<AnswerCitation>> getSeekRequests() {
        return seekRequests;
    }

    /** 初始化页面：episodeId 为 0 时默认搜索整个播客库。 */
    public void load(long episodeId) {
        this.episodeId = episodeId;
        taskRunner.execute(() -> {
            String title = "";
            if (episodeId > 0L && episodeRepository != null) {
                com.localpodcast.core.model.Episode episode =
                        episodeRepository.findEpisodeById(episodeId);
                title = episode == null ? "" : episode.title;
            }
            state.postValue(new KnowledgeAskUiState("", "", java.util.Collections.emptyList(),
                    false, false, episodeId > 0L ? episodeId : 0L, title,
                    knowledgeRepository.countIndexedEpisodes()));
        });
    }

    /** 提交问题；{@code libraryScope=true} 时检索整个本地播客库。 */
    public void ask(String question, boolean libraryScope) {
        if (question == null || question.trim().isEmpty()) {
            return;
        }
        String trimmed = question.trim();
        long scope = libraryScope || episodeId <= 0L ? 0L : episodeId;
        KnowledgeAskUiState current = state.getValue();
        state.setValue(new KnowledgeAskUiState(trimmed,
                current == null ? "" : current.getAnswer(),
                current == null ? java.util.Collections.emptyList() : current.getCitations(),
                current != null && current.hasEvidence(), true, scope,
                current == null ? "" : current.getEpisodeTitle(),
                current == null ? 0 : current.getIndexedCount()));
        taskRunner.execute(() -> {
            AnswerResult result = knowledgeRepository.ask(trimmed, scope);
            KnowledgeAskUiState after = state.getValue();
            state.postValue(new KnowledgeAskUiState(trimmed, result.getAnswer(),
                    result.getCitations(), result.hasEvidence(), false, scope,
                    after == null ? "" : after.getEpisodeTitle(),
                    knowledgeRepository.countIndexedEpisodes()));
        });
    }

    /** 点击证据引用：请求跳转到对应剧集与播放位置。 */
    public void onCitationClicked(AnswerCitation citation) {
        if (citation != null) {
            seekRequests.postValue(new Event<>(citation));
        }
    }
}
