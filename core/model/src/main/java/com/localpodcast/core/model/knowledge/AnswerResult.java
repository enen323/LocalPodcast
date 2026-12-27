package com.localpodcast.core.model.knowledge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 本地问答结果：抽取式答案 + 可跳转时间戳的证据引用。
 */
public final class AnswerResult {

    private final String question;
    private final String answer;
    private final List<AnswerCitation> citations;
    private final boolean hasEvidence;
    private final long scopeEpisodeId;

    public AnswerResult(String question, String answer, List<AnswerCitation> citations,
                        boolean hasEvidence, long scopeEpisodeId) {
        this.question = question == null ? "" : question;
        this.answer = answer == null ? "" : answer;
        this.citations = citations == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(citations));
        this.hasEvidence = hasEvidence;
        this.scopeEpisodeId = scopeEpisodeId;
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

    /** 本地索引是否命中有效证据；为 false 时答案提示补充转写，不编造内容。 */
    public boolean hasEvidence() {
        return hasEvidence;
    }

    /** 提问范围：0 表示整个本地播客库，&gt;0 表示单期剧集 id。 */
    public long getScopeEpisodeId() {
        return scopeEpisodeId;
    }
}
