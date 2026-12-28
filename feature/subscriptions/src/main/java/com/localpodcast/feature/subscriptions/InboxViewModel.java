package com.localpodcast.feature.subscriptions;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.InboxItem;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.InboxRepository;

import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 收件箱 ViewModel：只读观察 Room LiveData，写操作经仓库异步执行。
 */
@HiltViewModel
public class InboxViewModel extends ViewModel {

    private final InboxRepository inboxRepository;
    private final FeedRepository feedRepository;
    private final TaskRunner taskRunner;

    private final MutableLiveData<InboxQuery> query =
            new MutableLiveData<>(new InboxQuery(null, PAGE_SIZE));
    private final MediatorLiveData<InboxUiState> uiState = new MediatorLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    private List<InboxItem> items = Collections.emptyList();
    private List<Category> categories = Collections.emptyList();
    private int unreadCount;
    private boolean refreshing;

    @Inject
    public InboxViewModel(InboxRepository inboxRepository, FeedRepository feedRepository,
                          TaskRunner taskRunner) {
        this.inboxRepository = inboxRepository;
        this.feedRepository = feedRepository;
        this.taskRunner = taskRunner;

        uiState.setValue(new InboxUiState(items, categories, 0, null, false));
        uiState.addSource(Transformations.switchMap(query, q ->
                inboxRepository.observeInbox(0L, q.category, q.limit, 0)), value -> {
            items = value == null ? Collections.emptyList() : value;
            publish();
        });
        uiState.addSource(inboxRepository.observeUnreadCount(), value -> {
            unreadCount = value == null ? 0 : value;
            publish();
        });
        uiState.addSource(feedRepository.observeCategories(), value -> {
            categories = value == null ? Collections.emptyList() : value;
            publish();
        });
    }

    public LiveData<InboxUiState> getUiState() {
        return uiState;
    }

    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 选择分类筛选；null 表示全部。 */
    public void selectCategory(String category) {
        String normalized = category == null || category.trim().isEmpty() ? null : category;
        query.setValue(new InboxQuery(normalized, PAGE_SIZE));
        publish();
    }

    /** 加载下一页（每页 20 条）。 */
    public void loadMore() {
        InboxQuery current = query.getValue();
        int limit = current == null ? PAGE_SIZE : current.limit;
        if (items.size() < limit) {
            return;
        }
        query.setValue(new InboxQuery(current == null ? null : current.category, limit + PAGE_SIZE));
    }

    /** 标记单条已读。 */
    public void archive(long episodeId) {
        taskRunner.execute(() -> inboxRepository.archive(episodeId));
    }

    /** 全部标记已读。 */
    public void archiveAll() {
        taskRunner.execute(() -> inboxRepository.archiveAll());
    }

    /** 撤销归档。 */
    public void restore(long episodeId) {
        taskRunner.execute(() -> inboxRepository.restore(episodeId));
    }

    /** 下拉刷新所有订阅（与订阅页共用 SingleFlight）。 */
    public void refreshAll() {
        if (refreshing) {
            return;
        }
        refreshing = true;
        publish();
        taskRunner.execute(() -> {
            RefreshResult result = feedRepository.refreshAll();
            refreshing = false;
            if (result != null && result.isFailed()) {
                messages.postValue(new Event<>("刷新失败：" + result.getMessage()));
            }
            publishFromBackground();
        });
    }

    private void publish() {
        InboxQuery current = query.getValue();
        uiState.setValue(new InboxUiState(items, categories, unreadCount,
                current == null ? null : current.category, refreshing));
    }

    private void publishFromBackground() {
        InboxQuery current = query.getValue();
        uiState.postValue(new InboxUiState(items, categories, unreadCount,
                current == null ? null : current.category, refreshing));
    }

    private static final int PAGE_SIZE = 20;

    private static final class InboxQuery {
        private final String category;
        private final int limit;

        InboxQuery(String category, int limit) {
            this.category = category;
            this.limit = limit;
        }
    }
}
