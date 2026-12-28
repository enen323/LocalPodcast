package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.CategoryTag;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.FeedSource;
import com.localpodcast.core.model.FeedSourceResult;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.FeedSourceRepository;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 节目详情页 ViewModel：订阅信息、剧集分页列表、筛选与刷新。
 */
@HiltViewModel
public class FeedDetailViewModel extends PagedEpisodeViewModel {

    private final EpisodeRepository repository;
    private final FeedRepository feedRepository;
    private final FeedSourceRepository sourceRepository;
    private final DownloadService downloadService;
    private final MutableLiveData<Feed> feed = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> refreshing = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Event<Long>> unsubscribed = new MutableLiveData<>();

    @Inject
    public FeedDetailViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                               FeedSourceRepository sourceRepository,
                               DownloadService downloadService, TaskRunner taskRunner) {
        super(repository, taskRunner, null);
        this.repository = repository;
        this.feedRepository = feedRepository;
        this.sourceRepository = sourceRepository;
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
            } else if (result != null && result.getSwitchedSourceUrl() != null) {
                messages.postValue(new Event<>("已切换到备用源"));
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

    /** 观察当前订阅的 RSS 源列表。 */
    public LiveData<List<FeedSource>> observeSources() {
        return sourceRepository.observeSources(getFeedId());
    }

    /** 添加并校验备用源（不创建新订阅）。 */
    public void addSource(String rawUrl) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            FeedSourceResult result = sourceRepository.addSource(feedId, rawUrl);
            String message = result.isSuccess() ? "已添加备用源"
                    : (result.getMessage() == null ? "添加备用源失败" : "添加备用源失败：" + result.getMessage());
            messages.postValue(new Event<>(message));
        });
    }

    /** 将指定源设为主源。 */
    public void setPrimarySource(long sourceId) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            boolean ok = sourceRepository.setPrimarySource(feedId, sourceId);
            messages.postValue(new Event<>(ok ? "已切换主源" : "切换主源失败"));
            feed.postValue(feedRepository.findFeedById(feedId));
        });
    }

    /** 删除备用源。 */
    public void removeSource(long sourceId) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            boolean ok = sourceRepository.removeSource(feedId, sourceId);
            messages.postValue(new Event<>(ok ? "已删除备用源" : "当前主源不可删除"));
        });
    }

    /** 测试指定源连通性。 */
    public void testSource(long sourceId) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            FeedSourceResult result = sourceRepository.testSource(feedId, sourceId);
            messages.postValue(new Event<>(result.isSuccess() ? "订阅源可用"
                    : "订阅源不可用：" + result.getMessage()));
        });
    }

    /** 设置该订阅是否接收新节目更新通知。 */
    public void setNotifyEnabled(boolean enabled) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            feedRepository.setNotifyEnabled(feedId, enabled);
            feed.postValue(feedRepository.findFeedById(feedId));
        });
    }

    /** 观察自定义分类定义。 */
    public LiveData<List<String>> observeCustomCategories() {
        return feedRepository.observeCustomCategories();
    }

    /** 读取当前订阅的分类标签及其来源。 */
    public List<CategoryTag> getCategoryTags() {
        long feedId = getFeedId();
        return feedId <= 0L ? java.util.Collections.emptyList()
                : feedRepository.getCategoryTags(feedId);
    }

    /** 设置当前订阅的用户分类（保留源分类）。 */
    public void setUserCategories(List<String> categories) {
        long feedId = getFeedId();
        if (feedId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            feedRepository.setUserCategories(feedId, categories);
            feed.postValue(feedRepository.findFeedById(feedId));
        });
    }

    /** 新建自定义分类定义。 */
    public void createCustomCategory(String name) {
        if (name == null || name.trim().isEmpty()) {
            return;
        }
        taskRunner.execute(() -> feedRepository.createCustomCategory(name.trim()));
    }

    @Override
    protected EpisodeEmptyState getEmptyState() {
        return EpisodeEmptyState.NO_EPISODES;
    }
}
