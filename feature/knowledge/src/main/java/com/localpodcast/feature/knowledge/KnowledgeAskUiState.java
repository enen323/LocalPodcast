package com.localpodcast.feature.knowledge;

import com.localpodcast.core.model.knowledge.AnswerCitation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 播客问答界面状态。
 */
public final class KnowledgeAskUiState {

    private final String question;
    private final String answer;
    private final List<AnswerCitation> citations;
    private final boolean hasEvidence;
    private final boolean loading;
    private final long scopeEpisodeId;
    private final String episodeTitle;
    private final int indexedCount;

    public KnowledgeAskUiState(String question, String answer, List<AnswerCitation> citations,
                               boolean hasEvidence, boolean loading, long scopeEpisodeId,
                               String episodeTitle, int indexedCount) {
        this.question = question == null ? "" : question;
        this.answer = answer == null ? "" : answer;
        this.citations = citations == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(citations));
        this.hasEvidence = hasEvidence;
        this.loading = loading;
        this.scopeEpisodeId = scopeEpisodeId;
        this.episodeTitle = episodeTitle == null ? "" : episodeTitle;
        this.indexedCount = indexedCount;
    }

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    public List<AnswerCitation> getCitations() {
        return citations;
    }

    public boolean hasEvidence() {
        return hasEvidence;
    }

    public boolean isLoading() {
        return loading;
    }

    public long getScopeEpisodeId() {
        return scopeEpisodeId;
    }

    public String getEpisodeTitle() {
        return episodeTitle;
    }

    public int getIndexedCount() {
        return indexedCount;
    }
}
