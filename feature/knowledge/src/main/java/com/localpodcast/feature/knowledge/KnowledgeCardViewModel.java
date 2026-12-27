package com.localpodcast.feature.knowledge;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.file.OpmlFileStore;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import java.io.IOException;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 知识卡片 ViewModel：生成、刷新与章节时间戳跳转。
 */
@HiltViewModel
public class KnowledgeCardViewModel extends ViewModel {

    private final KnowledgeRepository knowledgeRepository;
    private final TaskRunner taskRunner;
    private final OpmlFileStore fileStore;

    private final MutableLiveData<KnowledgeCard> card = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<Long>> seekRequests = new MutableLiveData<>();

    private long episodeId;

    @Inject
    public KnowledgeCardViewModel(KnowledgeRepository knowledgeRepository, TaskRunner taskRunner,
                                  OpmlFileStore fileStore) {
        this.knowledgeRepository = knowledgeRepository;
        this.taskRunner = taskRunner;
        this.fileStore = fileStore;
    }

    public LiveData<KnowledgeCard> getCard() {
        return card;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    public LiveData<Event<Long>> getSeekRequests() {
        return seekRequests;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    /** 读取或生成知识卡片；forceRefresh 为 true 时重新生成。 */
    public void load(long episodeId, boolean forceRefresh) {
        this.episodeId = episodeId;
        if (episodeId <= 0L) {
            card.postValue(null);
            return;
        }
        loading.setValue(true);
        taskRunner.execute(() -> {
            KnowledgeCard result = knowledgeRepository.generateCard(episodeId, forceRefresh);
            loading.postValue(false);
            card.postValue(result);
            if (result == null) {
                messages.postValue(new Event<>("暂无转写或节目说明，无法生成知识卡片"));
            }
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

    /** 导入本地 SRT/VTT 转写并重新生成卡片。 */
    public void importTranscript(String content) {
        if (content == null) {
            return;
        }
        taskRunner.execute(() -> importTranscriptInternal(content));
    }

    /** 在后台线程导入并重建卡片。 */
    private void importTranscriptInternal(String content) {
        if (episodeId <= 0L || content == null) {
            return;
        }
        boolean ok = knowledgeRepository.importTranscript(episodeId, content, "LOCAL");
        if (!ok) {
            messages.postValue(new Event<>("未识别出有效的 SRT/VTT 字幕内容"));
            return;
        }
        messages.postValue(new Event<>("转写已导入并建立索引"));
        KnowledgeCard updated = knowledgeRepository.generateCard(episodeId, true);
        card.postValue(updated);
    }

    /** 抓取远程字幕并重新生成卡片。 */
    public void fetchRemoteTranscript() {
        if (episodeId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            boolean ok = knowledgeRepository.fetchRemoteTranscript(episodeId);
            if (!ok) {
                messages.postValue(new Event<>("未能抓取远程字幕，可导入本地 SRT/VTT 文件"));
                return;
            }
            messages.postValue(new Event<>("远程字幕已抓取并建立索引"));
            KnowledgeCard updated = knowledgeRepository.generateCard(episodeId, true);
            card.postValue(updated);
        });
    }

    /** 点击自动章节：请求跳转到章节起点。 */
    public void onChapterClicked(KnowledgeChapter chapter) {
        if (chapter != null) {
            seekRequests.postValue(new Event<>(chapter.getStartMs()));
        }
    }
}
