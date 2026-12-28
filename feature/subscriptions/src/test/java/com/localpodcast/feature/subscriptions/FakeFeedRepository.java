package com.localpodcast.feature.subscriptions;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.CategoryTag;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.FeedRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 测试替身：内存中的订阅仓库。
 */
class FakeFeedRepository implements FeedRepository {

    final MutableLiveData<List<FeedSummary>> summaries = new MutableLiveData<>();
    final MutableLiveData<List<Feed>> feeds = new MutableLiveData<>();
    final MutableLiveData<List<Category>> categories = new MutableLiveData<>();
    final MutableLiveData<List<String>> customCategories = new MutableLiveData<>();
    final java.util.Map<Long, List<String>> userCategories = new java.util.HashMap<>();

    SubscriptionResult subscribeResult = SubscriptionResult.subscribed(1L);
    RefreshResult refreshFeedResult = RefreshResult.updated(200, 1, 0, 0, 0);
    RefreshResult refreshAllResult = RefreshResult.updated(200, 1, 0, 0, 0);
    boolean unsubscribeResult = true;
    List<Long> episodeIds = new ArrayList<>();

    final List<String> subscribedUrls = new ArrayList<>();
    final List<Long> unsubscribedFeeds = new ArrayList<>();
    final List<Long> refreshedFeeds = new ArrayList<>();
    int refreshAllCalls;

    @Override
    public LiveData<List<Feed>> observeFeeds() {
        return feeds;
    }

    @Override
    public LiveData<List<Feed>> observeFeedsByCategory(String category) {
        return feeds;
    }

    @Override
    public LiveData<List<Category>> observeCategories() {
        return categories;
    }

    @Override
    public LiveData<List<FeedSummary>> observeFeedSummaries() {
        return summaries;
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
        unsubscribedFeeds.add(feedId);
        return unsubscribeResult;
    }

    @Override
    public RefreshResult refreshFeed(long feedId) {
        refreshedFeeds.add(feedId);
        return refreshFeedResult;
    }

    @Override
    public RefreshResult refreshAll() {
        refreshAllCalls++;
        return refreshAllResult;
    }

    /** 每订阅播放偏好覆盖。 */
    final Map<Long, PlaybackPreferences> playbackPreferences = new HashMap<>();

    @Override
    public void setKeepUpdated(long feedId, boolean keepUpdated) {
    }

    @Override
    public void updateAutoDownload(long feedId, boolean enabled, int limit) {
        // 测试替身无需真实落库
    }

    @Override
    public void updateAutoDownloadLimit(long feedId, int limit) {
        // 测试替身无需真实落库
    }

    @Override
    public void addRefreshListener(com.localpodcast.core.model.FeedRefreshListener listener) {
        // 测试替身无需真实触发回调
    }

    @Override
    public void updatePlaybackPreferences(long feedId, PlaybackPreferences preferences) {
        playbackPreferences.put(feedId, preferences);
    }

    @Override
    public PlaybackPreferences findPlaybackPreferences(long feedId) {
        PlaybackPreferences preferences = playbackPreferences.get(feedId);
        return preferences == null ? PlaybackPreferences.followGlobal() : preferences;
    }

    @Override
    public List<Long> getEpisodeIds(long feedId) {
        return episodeIds;
    }

    @Override
    public void setUserCategories(long feedId, List<String> categories) {
        userCategories.put(feedId, new ArrayList<>(categories));
    }

    @Override
    public List<CategoryTag> getCategoryTags(long feedId) {
        List<CategoryTag> tags = new ArrayList<>();
        List<String> names = userCategories.get(feedId);
        if (names != null) {
            for (String name : names) {
                tags.add(new CategoryTag(name, CategoryTag.ORIGIN_USER));
            }
        }
        return tags;
    }

    @Override
    public LiveData<List<String>> observeCustomCategories() {
        return customCategories;
    }

    @Override
    public void createCustomCategory(String name) {
        List<String> current = customCategories.getValue();
        List<String> updated = current == null ? new ArrayList<>() : new ArrayList<>(current);
        if (!updated.contains(name)) {
            updated.add(name);
            customCategories.setValue(updated);
        }
    }

    @Override
    public void renameCustomCategory(String oldName, String newName) {
        List<String> current = customCategories.getValue();
        if (current == null) {
            return;
        }
        List<String> updated = new ArrayList<>();
        for (String name : current) {
            updated.add(oldName.equals(name) ? newName : name);
        }
        customCategories.setValue(updated);
    }

    @Override
    public void setNotifyEnabled(long feedId, boolean enabled) {
        notifyEnabled.put(feedId, enabled);
    }

    final java.util.Map<Long, Boolean> notifyEnabled = new java.util.HashMap<>();

    @Override
    public void moveCustomCategory(String name, int direction) {
        List<String> current = customCategories.getValue();
        if (current == null) {
            return;
        }
        int index = current.indexOf(name);
        int target = index + direction;
        if (index < 0 || target < 0 || target >= current.size()) {
            return;
        }
        List<String> updated = new ArrayList<>(current);
        String moved = updated.remove(index);
        updated.add(target, moved);
        customCategories.setValue(updated);
    }

    @Override
    public void deleteCustomCategory(String name) {
        List<String> current = customCategories.getValue();
        if (current == null) {
            return;
        }
        List<String> updated = new ArrayList<>();
        for (String item : current) {
            if (!name.equals(item)) {
                updated.add(item);
            }
        }
        customCategories.setValue(updated);
    }
}
