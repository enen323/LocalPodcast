package com.localpodcast.feature.notes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;
import com.localpodcast.core.playback.PlaybackController;

import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 文字稿页 ViewModel：读取/抓取 RSS Transcript，维护当前播放高亮句并支持点击跳转。
 */
@HiltViewModel
public class TranscriptViewModel extends ViewModel {

    /** 加载失败提示。 */
    public static final String MSG_FETCH_FAILED = "文字稿加载失败，请检查网络后重试";
    /** 无文字稿提示。 */
    public static final String MSG_UNAVAILABLE = "该剧集暂无可用文字稿";
    /** 内容为空提示。 */
    public static final String MSG_EMPTY = "文字稿内容为空";

    private final KnowledgeRepository knowledgeRepository;
    private final EpisodeRepository episodeRepository;
    private final PlaybackController playbackController;
    private final TaskRunner taskRunner;

    private final MutableLiveData<Long> episodeId = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> status = new MutableLiveData<>();
    private final MutableLiveData<Integer> currentIndex = new MutableLiveData<>(-1);

    private final MediatorLiveData<List<SubtitleCue>> cues = new MediatorLiveData<>();
    private LiveData<List<SubtitleCue>> cuesSource;

    @Inject
    public TranscriptViewModel(KnowledgeRepository knowledgeRepository,
                               EpisodeRepository episodeRepository,
                               PlaybackController playbackController,
                               TaskRunner taskRunner) {
        this.knowledgeRepository = knowledgeRepository;
        this.episodeRepository = episodeRepository;
        this.playbackController = playbackController;
        this.taskRunner = taskRunner;
        cues.setValue(Collections.emptyList());
    }

    /** 加载指定剧集的文字稿：先读缓存，无缓存时抓取 RSS Transcript。 */
    public void load(long episodeIdValue) {
        episodeId.setValue(episodeIdValue);
        loading.setValue(true);
        status.setValue(null);
        attachCues(episodeIdValue);
        taskRunner.execute(() -> {
            boolean available = knowledgeRepository.hasTranscript(episodeIdValue);
            if (!available) {
                Episode episode = episodeRepository == null
                        ? null : episodeRepository.findEpisodeById(episodeIdValue);
                boolean hasUrl = episode != null && episode.transcriptUrl != null
                        && !episode.transcriptUrl.trim().isEmpty();
                if (!hasUrl) {
                    status.postValue(MSG_UNAVAILABLE);
                } else {
                    boolean fetched = knowledgeRepository.fetchRemoteTranscript(episodeIdValue);
                    if (!fetched) {
                        status.postValue(MSG_FETCH_FAILED);
                    }
                }
            }
            loading.postValue(false);
        });
    }

    /** 重试加载当前剧集文字稿。 */
    public void retry() {
        Long id = episodeId.getValue();
        if (id != null && id > 0L) {
            load(id);
        }
    }

    private void attachCues(long episodeIdValue) {
        if (cuesSource != null) {
            cues.removeSource(cuesSource);
        }
        cuesSource = knowledgeRepository.observeTranscript(episodeIdValue);
        cues.addSource(cuesSource, value -> {
            List<SubtitleCue> list = value == null ? Collections.emptyList() : value;
            cues.setValue(list);
            if (!Boolean.TRUE.equals(loading.getValue())) {
                if (list.isEmpty() && status.getValue() == null) {
                    // 加载完成后由状态文案说明空内容，避免列表为空白。
                }
            }
        });
    }

    public LiveData<List<SubtitleCue>> getCues() {
        return cues;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<String> getStatus() {
        return status;
    }

    public LiveData<Integer> getCurrentIndex() {
        return currentIndex;
    }

    public LiveData<PlaybackState> getPlaybackState() {
        return playbackController == null ? new MutableLiveData<>(null)
                : playbackController.getState();
    }

    /**
     * 点击文字稿条目跳转到对应音频位置；若当前播放的不是本剧集则从该位置开始播放。
     */
    public void seekToCue(SubtitleCue cue) {
        if (cue == null || playbackController == null) {
            return;
        }
        Long id = episodeId.getValue();
        if (id == null || id <= 0L) {
            return;
        }
        long positionMs = Math.max(0L, cue.getStartMs());
        if (playbackController.getCurrentEpisodeId() == id) {
            playbackController.seekTo(positionMs);
        } else {
            playbackController.playNow(id, positionMs);
        }
    }

    /** 按播放位置更新当前高亮句下标；没有匹配时返回 -1。 */
    public void updatePosition(long positionMs) {
        List<SubtitleCue> list = cues.getValue();
        if (list == null || list.isEmpty()) {
            currentIndex.setValue(-1);
            return;
        }
        int index = -1;
        for (int i = 0; i < list.size(); i++) {
            SubtitleCue cue = list.get(i);
            if (cue.getStartMs() <= positionMs) {
                index = i;
            } else {
                break;
            }
        }
        currentIndex.setValue(index);
    }
}
