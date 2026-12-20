package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.parser.shownotes.ShownotesCleaner;
import com.localpodcast.core.parser.shownotes.ShownotesContent;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 剧集详情 ViewModel：剧集信息、播放进度、下载状态与清洗后的 shownotes。
 */
@HiltViewModel
public class EpisodeDetailViewModel extends ViewModel {

    private final EpisodeRepository repository;
    private final FeedRepository feedRepository;
    private final TaskRunner taskRunner;

    private final MutableLiveData<EpisodeDetailUiState> state = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<Long>> seekRequests = new MutableLiveData<>();

    private long episodeId;

    @Inject
    public EpisodeDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                                  TaskRunner taskRunner) {
        this.repository = repository;
        this.feedRepository = feedRepository;
        this.taskRunner = taskRunner;
    }

    /** 剧集详情界面状态。 */
    public LiveData<EpisodeDetailUiState> getState() {
        return state;
    }

    /** 一次性提示消息。 */
    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 时间戳跳转请求（携带播放位置，毫秒）。 */
    public LiveData<Event<Long>> getSeekRequests() {
        return seekRequests;
    }

    /**
     * 载入剧集详情；清洗与解析在后台线程完成。
     */
    public void load(long episodeId) {
        this.episodeId = episodeId;
        state.setValue(new EpisodeDetailUiState(episodeId, null, null, null, null, null, false,
                false, false, 0, null, false, false, false, null, true, false));
        taskRunner.execute(() -> state.postValue(buildState(episodeId)));
    }

    /**
     * 收藏 / 取消收藏。
     */
    public void toggleFavorite() {
        if (episodeId <= 0L) {
            return;
        }
        EpisodeDetailUiState current = state.getValue();
        if (current == null) {
            return;
        }
        boolean favorite = !current.isFavorite();
        taskRunner.execute(() -> {
            repository.setFavorite(episodeId, favorite);
            state.postValue(buildState(episodeId));
        });
    }

    /**
     * 时间戳链接：请求跳转到对应播放位置。
     */
    public void onTimestampLink(long positionMs) {
        seekRequests.postValue(new Event<>(positionMs));
    }

    private EpisodeDetailUiState buildState(long episodeId) {
        Episode episode = repository.findEpisodeById(episodeId);
        if (episode == null) {
            return new EpisodeDetailUiState(episodeId, null, null, null, null, null, false, false,
                    false, 0, null, false, false, false, null, false, true);
        }
        Feed feed = feedRepository == null ? null : feedRepository.findFeedById(episode.feedId);
        PlaybackProgress progress = repository.findProgress(episodeId);
        DownloadState downloadState = repository.findDownloadState(episodeId);
        String html = episode.contentHtml != null && !episode.contentHtml.trim().isEmpty()
                ? episode.contentHtml : episode.description;
        ShownotesContent shownotes = ShownotesCleaner.clean(html);
        int percent = 0;
        if (progress != null) {
            if (progress.completed) {
                percent = 100;
            } else if (progress.durationMs > 0L) {
                percent = (int) Math.min(100L, progress.positionMs * 100L / progress.durationMs);
            } else if (progress.positionMs > 0L) {
                percent = 50;
            }
        }
        return new EpisodeDetailUiState(episodeId, episode.title,
                feed == null ? null : feed.title, episode.publishedAt, episode.durationMs,
                episode.sizeBytes, episode.favorite, episode.mediaKind == com.localpodcast.core.model.MediaKind.VIDEO,
                episode.isPlayable(), percent, downloadState,
                downloadState == DownloadState.COMPLETED, episode.chaptersUrl != null
                && !episode.chaptersUrl.trim().isEmpty(),
                episode.transcriptUrl != null && !episode.transcriptUrl.trim().isEmpty(),
                shownotes, false, false);
    }
}
