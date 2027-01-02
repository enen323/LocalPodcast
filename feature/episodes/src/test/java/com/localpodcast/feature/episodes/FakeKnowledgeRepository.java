package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 测试替身：返回预设的知识卡片并记录生成请求。 */
class FakeKnowledgeRepository implements KnowledgeRepository {

    KnowledgeCard card;
    final List<Long> generateRequests = new ArrayList<>();

    @Override
    public boolean importTranscript(long episodeId, String content, String source) {
        return false;
    }

    @Override
    public boolean fetchRemoteTranscript(long episodeId) {
        return false;
    }

    @Override
    public boolean hasTranscript(long episodeId) {
        return false;
    }

    @Override
    public LiveData<List<SubtitleCue>> observeTranscript(long episodeId) {
        return new MutableLiveData<>(Collections.emptyList());
    }

    @Override
    public int countIndexedEpisodes() {
        return 0;
    }

    @Override
    public KnowledgeCard getCard(long episodeId) {
        return card;
    }

    @Override
    public KnowledgeCard generateCard(long episodeId, boolean forceRefresh) {
        generateRequests.add(episodeId);
        return card;
    }

    @Override
    public LiveData<KnowledgeCard> observeCard(long episodeId) {
        return new MutableLiveData<>(card);
    }

    @Override
    public LiveData<List<KnowledgeCard>> observeCards() {
        return new MutableLiveData<>(Collections.emptyList());
    }

    @Override
    public AnswerResult ask(String question, long episodeId) {
        return null;
    }
}
