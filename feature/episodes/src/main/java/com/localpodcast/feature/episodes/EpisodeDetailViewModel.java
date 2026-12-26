package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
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
    private final DownloadService downloadService;
    private final DownloadGuard downloadGuard;
    private final TaskRunner taskRunner;
    private final PlaybackProgressRepository progressRepository;

    private final MutableLiveData<EpisodeDetailUiState> state = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<Long>> seekRequests = new MutableLiveData<>();

    private long episodeId;

    public EpisodeDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                                  DownloadService downloadService, DownloadGuard downloadGuard,
                                  TaskRunner taskRunner) {
        this(repository, feedRepository, downloadService, downloadGuard, taskRunner, null);
    }

    @Inject
    public EpisodeDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                                  DownloadService downloadService, DownloadGuard downloadGuard,
                                  TaskRunner taskRunner,
                                  PlaybackProgressRepository progressRepository) {
        this.repository = repository;
        this.feedRepository = feedRepository;
        this.downloadService = downloadService;
        this.downloadGuard = downloadGuard;
        this.taskRunner = taskRunner;
        this.progressRepository = progressRepository;
    }

    /**
     * 重置进度：位置归零并标记为未完成，剧集会重新出现在未听列表中。
     */
    public void resetProgress() {
        if (episodeId <= 0L || progressRepository == null) {
            return;
        }
        taskRunner.execute(() -> {
            progressRepository.reset(episodeId);
            state.postValue(buildState(episodeId));
        });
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
     * 下载操作：按当前下载状态执行下载、暂停、继续、取消、重试或删除。
     */
    public void toggleDownload() {
        if (episodeId <= 0L) {
            return;
        }
        EpisodeDetailUiState current = state.getValue();
        DownloadState downloadState = current == null ? null : current.getDownloadState();
        taskRunner.execute(() -> {
            if (downloadState == null) {
                downloadService.enqueue(episodeId);
            } else {
                switch (downloadState) {
                    case QUEUED:
                        downloadService.cancel(episodeId);
                        break;
                    case DOWNLOADING:
                        downloadService.pause(episodeId);
                        break;
                    case PAUSED:
                        downloadService.resume(episodeId);
                        break;
                    case FAILED:
                        downloadService.retry(episodeId);
                        break;
                    case COMPLETED:
                    default:
                        downloadService.deleteDownload(episodeId);
                        break;
                }
            }
            state.postValue(buildState(episodeId));
        });
    }

    /** 该剧集是否正在播放（删除下载前需要提示）。 */
    public boolean isCurrentlyPlaying() {
        return downloadGuard != null && downloadGuard.isCurrentlyPlaying(episodeId);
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
