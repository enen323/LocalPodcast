package com.localpodcast.feature.subscriptions;

import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.InboxItem;
import com.localpodcast.core.model.repository.InboxRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * 测试替身：内存中的收件箱仓库。
 */
class FakeInboxRepository implements InboxRepository {

    final MutableLiveData<List<InboxItem>> items = new MutableLiveData<>();
    final MutableLiveData<Integer> unreadCount = new MutableLiveData<>(0);

    final List<Long> archived = new ArrayList<>();
    final List<Long> restored = new ArrayList<>();
    int archiveAllCalls;
    long baseline;
    String lastCategory;
    int lastLimit;

    @Override
    public androidx.lifecycle.LiveData<List<InboxItem>> observeInbox(long feedId, String category,
                                                                    int limit, int offset) {
        lastCategory = category;
        lastLimit = limit;
        return items;
    }

    @Override
    public androidx.lifecycle.LiveData<Integer> observeUnreadCount() {
        return unreadCount;
    }

    @Override
    public void archive(long episodeId) {
        archived.add(episodeId);
    }

    @Override
    public void archiveAll() {
        archiveAllCalls++;
    }

    @Override
    public void restore(long episodeId) {
        restored.add(episodeId);
    }

    @Override
    public void setBaseline(long timestamp) {
        baseline = timestamp;
    }

    @Override
    public long getBaseline() {
        return baseline;
    }
}
