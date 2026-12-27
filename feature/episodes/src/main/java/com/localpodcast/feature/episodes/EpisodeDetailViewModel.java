package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 剧集详情 ViewModel：剧集信息、播放进度、下载状态与本期知识卡片。
 */
@HiltViewModel
public class EpisodeDetailViewModel extends ViewModel {

    private final EpisodeRepository repository;
    private final FeedRepository feedRepository;
    private final DownloadService downloadService;
    private final DownloadGuard downloadGuard;
    private final TaskRunner taskRunner;
    private final KnowledgeRepository knowledgeRepository;

    private final MutableLiveData<EpisodeDetailUiState> state = new MutableLiveData<>();

    private long episodeId;

    public EpisodeDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                                  DownloadService downloadService, DownloadGuard downloadGuard,
                                  TaskRunner taskRunner) {
        this(repository, feedRepository, downloadService, downloadGuard, taskRunner, null);
    }

    @Inject
    public EpisodeDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                                  DownloadService downloadService, DownloadGuard downloadGuard,
                                  TaskRunner taskRunner, KnowledgeRepository knowledgeRepository) {
        this.repository = repository;
        this.feedRepository = feedRepository;
        this.downloadService = downloadService;
        this.downloadGuard = downloadGuard;
        this.taskRunner = taskRunner;
        this.knowledgeRepository = knowledgeRepository;
    }

    /** 剧集详情界面状态。 */
    public LiveData<EpisodeDetailUiState> getState() {
        return state;
    }

    /**
     * 载入剧集详情；在后台线程查询。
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

    private EpisodeDetailUiState buildState(long episodeId) {
        Episode episode = repository.findEpisodeById(episodeId);
        if (episode == null) {
            return new EpisodeDetailUiState(episodeId, null, null, null, null, null, false, false,
                    false, 0, null, false, false, false, null, false, true);
        }
        Feed feed = feedRepository == null ? null : feedRepository.findFeedById(episode.feedId);
        PlaybackProgress progress = repository.findProgress(episodeId);
        DownloadState downloadState = repository.findDownloadState(episodeId);
        KnowledgeCard card = knowledgeRepository == null
                ? null : knowledgeRepository.generateCard(episodeId, false);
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
                card, false, false);
    }
}
