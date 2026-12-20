package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 节目详情页 ViewModel：订阅信息、剧集分页列表、筛选与刷新。
 */
@HiltViewModel
public class FeedDetailViewModel extends PagedEpisodeViewModel {

    private final EpisodeRepository repository;
    private final FeedRepository feedRepository;
    private final DownloadService downloadService;
    private final MutableLiveData<Feed> feed = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> refreshing = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Event<Long>> unsubscribed = new MutableLiveData<>();

    @Inject
    public FeedDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                               DownloadService downloadService, TaskRunner taskRunner) {
        super(repository, taskRunner, null);
        this.repository = repository;
        this.feedRepository = feedRepository;
        this.downloadService = downloadService;
    }

    /**
     * 载入指定订阅：订阅信息 + 该订阅的剧集列表。
     */
    public void setFeedId(long feedId) {
        if (getTemplate() != null && getTemplate().getFeedId() == feedId) {
            return;
        }
        taskRunner.execute(() -> {
            Feed loaded = feedRepository == null ? null : feedRepository.findFeedById(feedId);
            feed.postValue(loaded);
        });
        applyQuery(EpisodeQuery.builder().feedId(feedId).build());
    }

    /** 当前订阅信息。 */
    public LiveData<Feed> getFeed() {
        return feed;
    }

    /** 一次性提示消息。 */
    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 是否正在刷新。 */
    public LiveData<Boolean> getRefreshing() {
        return refreshing;
    }

    /** 取消订阅完成事件（携带订阅 id）。 */
    public LiveData<Event<Long>> getUnsubscribed() {
        return unsubscribed;
    }

    /** 当前订阅 id。 */
    public long getFeedId() {
        return getTemplate() == null ? 0L : getTemplate().getFeedId();
    }

    /** 切换筛选口径。 */
    public void selectFilter(EpisodeFilter filter) {
        setFilter(filter);
    }

    /**
     * 刷新当前订阅。
     */
    public void refreshFeed() {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        refreshing.setValue(Boolean.TRUE);
        taskRunner.execute(() -> {
            RefreshResult result = feedRepository.refreshFeed(feedId);
            refreshing.postValue(Boolean.FALSE);
            if (result != null && result.isFailed()) {
                messages.postValue(new Event<>("刷新失败：" + result.getMessage()));
            }
            Feed loaded = feedRepository == null ? null : feedRepository.findFeedById(feedId);
            feed.postValue(loaded);
        });
    }

    /**
     * 取消订阅。
     */
    public void unsubscribe() {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            feedRepository.unsubscribe(feedId);
            unsubscribed.postValue(new Event<>(feedId));
        });
    }

    /**
     * 下载该订阅下全部未下载的剧集。
     */
    public void downloadAll() {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> downloadService.enqueueAll(feedId));
        messages.postValue(new Event<>("已加入下载队列"));
    }

    /**
     * 开关该订阅的自动下载。
     */
    public void setAutoDownloadEnabled(boolean enabled) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            Feed current = feedRepository.findFeedById(feedId);
            int limit = current == null ? 3 : current.autoDownloadLimit;
            feedRepository.updateAutoDownload(feedId, enabled, limit);
            feed.postValue(feedRepository.findFeedById(feedId));
        });
    }

    /**
     * 设置自动下载保留的最近条数。
     */
    public void setAutoDownloadLimit(int limit) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            feedRepository.updateAutoDownloadLimit(feedId, limit);
            feed.postValue(feedRepository.findFeedById(feedId));
        });
    }

    /**
     * 收藏 / 取消收藏列表中的剧集。
     */
    public void toggleFavorite(EpisodeItem item) {
        if (item == null) {
            return;
        }
        long episodeId = item.getEpisodeId();
        boolean favorite = !item.isFavorite();
        taskRunner.execute(() -> repository.setFavorite(episodeId, favorite));
    }

    @Override
    protected EpisodeEmptyState getEmptyState() {
        return EpisodeEmptyState.NO_EPISODES;
    }
}
