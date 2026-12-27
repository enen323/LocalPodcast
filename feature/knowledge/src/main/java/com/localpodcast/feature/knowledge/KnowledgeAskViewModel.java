package com.localpodcast.feature.knowledge;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import android.net.Uri;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.file.OpmlFileStore;
import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import java.io.IOException;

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
    private final OpmlFileStore fileStore;

    private final MutableLiveData<KnowledgeAskUiState> state = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<AnswerCitation>> seekRequests = new MutableLiveData<>();

    private long episodeId;

    @Inject
    public KnowledgeAskViewModel(KnowledgeRepository knowledgeRepository,
                                 EpisodeRepository episodeRepository,
                                 TaskRunner taskRunner, OpmlFileStore fileStore) {
        this.knowledgeRepository = knowledgeRepository;
        this.episodeRepository = episodeRepository;
        this.taskRunner = taskRunner;
        this.fileStore = fileStore;
    }

    public LiveData<KnowledgeAskUiState> getState() {
        return state;
    }

    public LiveData<Event<String>> getMessages() {
        return messages;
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

    /** 从用户选择的文件导入本地 SRT/VTT 转写。 */
    public void importTranscript(Uri uri) {
        if (uri == null || fileStore == null) {
            return;
        }
        taskRunner.execute(() -> {
            String content;
            try {
                content = fileStore.readText(uri);
            } catch (IOException e) {
                messages.postValue(new Event<>("读取文件失败：" + e.getMessage()));
                return;
            }
            importTranscriptInternal(content);
        });
    }

    /** 导入本地 SRT/VTT 转写并重建索引与知识卡片。 */
    public void importTranscript(String content) {
        if (content == null) {
            return;
        }
        taskRunner.execute(() -> importTranscriptInternal(content));
    }

    /** 在后台线程导入并重建索引（调用方需已在 TaskRunner 中）。 */
    private void importTranscriptInternal(String content) {
        if (episodeId <= 0L || content == null) {
            return;
        }
        boolean ok = knowledgeRepository.importTranscript(episodeId, content, "LOCAL");
        messages.postValue(new Event<>(ok
                ? "转写已导入并建立索引" : "未识别出有效的 SRT/VTT 字幕内容"));
        if (ok) {
            knowledgeRepository.generateCard(episodeId, true);
        }
        refreshIndexedCount();
    }

    /** 抓取 podcast:transcript 指向的远程字幕。 */
    public void fetchRemoteTranscript() {
        if (episodeId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            boolean ok = knowledgeRepository.fetchRemoteTranscript(episodeId);
            messages.postValue(new Event<>(ok
                    ? "远程字幕已抓取并建立索引" : "未能抓取远程字幕，可导入本地 SRT/VTT 文件"));
            if (ok) {
                knowledgeRepository.generateCard(episodeId, true);
            }
            refreshIndexedCount();
        });
    }

    /** 点击证据引用：请求跳转到对应剧集与播放位置。 */
    public void onCitationClicked(AnswerCitation citation) {
        if (citation != null) {
            seekRequests.postValue(new Event<>(citation));
        }
    }

    private void refreshIndexedCount() {
        KnowledgeAskUiState current = state.getValue();
        state.postValue(new KnowledgeAskUiState(
                current == null ? "" : current.getQuestion(),
                current == null ? "" : current.getAnswer(),
                current == null ? java.util.Collections.emptyList() : current.getCitations(),
                current != null && current.hasEvidence(), false,
                current == null ? 0L : current.getScopeEpisodeId(),
                current == null ? "" : current.getEpisodeTitle(),
                knowledgeRepository.countIndexedEpisodes()));
    }
}
