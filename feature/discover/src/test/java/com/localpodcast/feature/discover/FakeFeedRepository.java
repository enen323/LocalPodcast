package com.localpodcast.feature.discover;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.CategoryTag;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedRefreshListener;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.FeedRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * 测试替身：只记录订阅调用的订阅仓库。
 */
class FakeFeedRepository implements FeedRepository {

    SubscriptionResult subscribeResult = SubscriptionResult.subscribed(1L);
    final List<String> subscribedUrls = new ArrayList<>();

    @Override
    public LiveData<List<Feed>> observeFeeds() {
        return new MutableLiveData<>();
    }

    @Override
    public LiveData<List<Feed>> observeFeedsByCategory(String category) {
        return new MutableLiveData<>();
    }

    @Override
    public LiveData<List<Category>> observeCategories() {
        return new MutableLiveData<>();
    }

    @Override
    public Feed findFeedById(long feedId) {
        return null;
    }

    @Override
    public Feed findFeedByUrl(String url) {
        return null;
    }

    @Override
    public SubscriptionResult subscribe(String rawUrl) {
        subscribedUrls.add(rawUrl);
        return subscribeResult;
    }

    @Override
    public boolean unsubscribe(long feedId) {
        return false;
    }

    @Override
    public RefreshResult refreshFeed(long feedId) {
        return RefreshResult.updated(200, 0, 0, 0, 0);
    }

    @Override
    public RefreshResult refreshAll() {
        return RefreshResult.updated(200, 0, 0, 0, 0);
    }

    @Override
    public void setKeepUpdated(long feedId, boolean keepUpdated) {
    }

    @Override
    public void updatePlaybackPreferences(long feedId, PlaybackPreferences preferences) {
    }

    @Override
    public PlaybackPreferences findPlaybackPreferences(long feedId) {
        return null;
    }

    @Override
    public List<Long> getEpisodeIds(long feedId) {
        return new ArrayList<>();
    }

    @Override
    public void updateAutoDownload(long feedId, boolean enabled, int limit) {
    }

    @Override
    public void updateAutoDownloadLimit(long feedId, int limit) {
    }

    @Override
    public void addRefreshListener(FeedRefreshListener listener) {
    }

    @Override
    public LiveData<List<FeedSummary>> observeFeedSummaries() {
        return new MutableLiveData<>();
    }

    @Override
    public void setUserCategories(long feedId, List<String> categories) {
    }

    @Override
    public List<CategoryTag> getCategoryTags(long feedId) {
        return new ArrayList<>();
    }

    @Override
    public LiveData<List<String>> observeCustomCategories() {
        return new MutableLiveData<>();
    }

    @Override
    public void createCustomCategory(String name) {
    }

    @Override
    public void renameCustomCategory(String oldName, String newName) {
    }

    @Override
    public void deleteCustomCategory(String name) {
    }

    @Override
    public void moveCustomCategory(String name, int direction) {
    }

    @Override
    public void setNotifyEnabled(long feedId, boolean enabled) {
    }
}
