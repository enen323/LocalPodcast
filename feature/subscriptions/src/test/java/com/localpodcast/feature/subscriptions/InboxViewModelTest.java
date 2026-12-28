package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.InboxItem;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 收件箱 ViewModel 单测：筛选、分页、归档与刷新。
 */
public class InboxViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeInboxRepository inboxRepository;
    private FakeFeedRepository feedRepository;
    private InboxViewModel viewModel;
    private final androidx.lifecycle.Observer<InboxUiState> observer = state -> { };

    @Before
    public void setUp() {
        inboxRepository = new FakeInboxRepository();
        feedRepository = new FakeFeedRepository();
        TaskRunner immediateRunner = Runnable::run;
        viewModel = new InboxViewModel(inboxRepository, feedRepository, immediateRunner);
        viewModel.getUiState().observeForever(observer);
        inboxRepository.items.setValue(Collections.emptyList());
        inboxRepository.unreadCount.setValue(0);
        feedRepository.categories.setValue(Collections.emptyList());
    }

    @After
    public void tearDown() {
        viewModel.getUiState().removeObserver(observer);
    }

    @Test
    public void observesInboxItemsAndUnreadCount() {
        inboxRepository.items.setValue(Collections.singletonList(item(1L)));
        inboxRepository.unreadCount.setValue(1);

        InboxUiState state = viewModel.getUiState().getValue();
        assertEquals(1, state.getItems().size());
        assertEquals(1, state.getUnreadCount());
        assertFalse(state.isEmpty());
        assertFalse(state.isFiltered());
    }

    @Test
    public void categorySelectionAndLoadMoreChangeQuery() {
        viewModel.selectCategory("科技");
        assertEquals("科技", viewModel.getUiState().getValue().getSelectedCategory());
        assertEquals("科技", inboxRepository.lastCategory);
        assertTrue(viewModel.getUiState().getValue().isFiltered());

        List<InboxItem> items = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            items.add(item(i));
        }
        inboxRepository.items.setValue(items);
        viewModel.loadMore();
        assertEquals(40, inboxRepository.lastLimit);

        // 未满一页时不重复加载
        inboxRepository.items.setValue(items.subList(0, 3));
        viewModel.loadMore();
        assertEquals(40, inboxRepository.lastLimit);

        viewModel.selectCategory(null);
        assertNull(viewModel.getUiState().getValue().getSelectedCategory());
        assertEquals(20, inboxRepository.lastLimit);
    }

    @Test
    public void archiveRestoreAndRefreshDelegateToRepositories() {
        viewModel.archive(7L);
        viewModel.restore(7L);
        viewModel.archiveAll();
        viewModel.refreshAll();

        assertEquals(Collections.singletonList(7L), inboxRepository.archived);
        assertEquals(Collections.singletonList(7L), inboxRepository.restored);
        assertEquals(1, inboxRepository.archiveAllCalls);
        assertEquals(1, feedRepository.refreshAllCalls);
        assertFalse(viewModel.getUiState().getValue().isRefreshing());
    }

    @Test
    public void categoriesAreExposedForFiltering() {
        feedRepository.categories.setValue(Arrays.asList(
                new Category("科技", 2), new Category("历史", 1)));
        assertEquals(2, viewModel.getUiState().getValue().getCategories().size());
    }

    private static InboxItem item(long id) {
        Episode episode = new Episode();
        episode.id = id;
        episode.feedId = 1L;
        episode.title = "第 " + id + " 期";
        return new InboxItem(episode, "示例播客", null, false, null, 1_000L, null);
    }
}
