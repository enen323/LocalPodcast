package com.localpodcast.feature.discover;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.core.model.DiscoverResult;
import com.localpodcast.core.model.SubscriptionResult;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;

/**
 * 播客发现页 ViewModel 单测：按需查询、离线/关闭保护、订阅复用与状态展示。
 */
public class DiscoverViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakePodcastDirectory directory;
    private FakeFeedRepository feedRepository;
    private FakeDiscoverSettings settings;
    private FakeNetworkAvailability network;
    private DiscoverViewModel viewModel;

    @Before
    public void setUp() {
        directory = new FakePodcastDirectory();
        feedRepository = new FakeFeedRepository();
        settings = new FakeDiscoverSettings();
        network = new FakeNetworkAvailability();
        directory.result = DiscoverResult.success(Collections.singletonList(item("Tech Talk")));
    }

    private DiscoverViewModel create() {
        DiscoverViewModel created = new DiscoverViewModel(directory, feedRepository, settings,
                network, Runnable::run);
        created.getUiState().observeForever(state -> {
        });
        return created;
    }

    @Test
    public void loadsTopCategoryOnPageOpen() {
        viewModel = create();

        DiscoverUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isAvailable());
        assertFalse(state.isLoading());
        assertEquals(DiscoverViewModel.CATEGORY_TOP, state.getSelectedCategory());
        assertEquals(1, state.getItems().size());
        assertEquals(Collections.singletonList(DiscoverViewModel.CATEGORY_TOP), directory.requests);
        assertEquals(25, directory.limits.get(0).intValue());
        // 目录结果只进入界面状态，不触发订阅
        assertTrue(feedRepository.subscribedUrls.isEmpty());
    }

    @Test
    public void switchingCategoryRequestsNewCategoryAndKeepsSubscribedState() {
        viewModel = create();
        feedRepository.subscribeResult = SubscriptionResult.subscribed(1L);
        viewModel.subscribe(viewModel.getUiState().getValue().getItems().get(0));

        DiscoverItem newsItem = item("News Now");
        directory.result = DiscoverResult.success(Collections.singletonList(newsItem));
        viewModel.selectCategory(DiscoverViewModel.CATEGORY_NEWS);

        DiscoverUiState state = viewModel.getUiState().getValue();
        assertEquals(DiscoverViewModel.CATEGORY_NEWS, state.getSelectedCategory());
        assertEquals("News Now", state.getItems().get(0).getTitle());
        assertEquals(DiscoverViewModel.CATEGORY_NEWS, directory.requests.get(1));
        // 再次选择已经加载完成的同一分类不发起额外请求
        viewModel.selectCategory(DiscoverViewModel.CATEGORY_NEWS);
        assertEquals(2, directory.requests.size());
    }

    @Test
    public void offlineDoesNotRequestDirectoryAndExposesOfflineState() {
        network.connected = false;
        viewModel = create();

        DiscoverUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isOffline());
        assertFalse(state.isAvailable());
        assertEquals(0, directory.requests.size());
        assertTrue(state.isEmpty());

        network.connected = true;
        viewModel.refreshAvailability();
        assertTrue(directory.requests.size() == 1);
        assertTrue(viewModel.getUiState().getValue().isAvailable());
    }

    @Test
    public void disabledSettingDoesNotRequestDirectory() {
        settings.enabled = false;
        viewModel = create();

        DiscoverUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isDisabled());
        assertEquals(0, directory.requests.size());

        settings.enabled = true;
        viewModel.refreshAvailability();
        assertEquals(1, directory.requests.size());
        assertTrue(viewModel.getUiState().getValue().isAvailable());
    }

    @Test
    public void subscribeReusesFeedRepositoryAndMarksItemSubscribed() {
        viewModel = create();
        DiscoverItem item = viewModel.getUiState().getValue().getItems().get(0);

        viewModel.subscribe(item);

        assertEquals(Collections.singletonList(item.getFeedUrl()), feedRepository.subscribedUrls);
        DiscoverUiState state = viewModel.getUiState().getValue();
        assertTrue(state.isSubscribed(item));
        assertEquals("订阅成功", viewModel.getMessages().getValue().consume());
    }

    @Test
    public void duplicateSubscriptionIsReportedAndMarkedSubscribed() {
        viewModel = create();
        DiscoverItem item = viewModel.getUiState().getValue().getItems().get(0);
        feedRepository.subscribeResult = SubscriptionResult.duplicate(9L);

        viewModel.subscribe(item);

        assertTrue(viewModel.getUiState().getValue().isSubscribed(item));
        assertEquals("该订阅已存在", viewModel.getMessages().getValue().consume());
    }

    @Test
    public void failedSubscriptionKeepsItemUnsubscribedAndShowsReason() {
        viewModel = create();
        DiscoverItem item = viewModel.getUiState().getValue().getItems().get(0);
        feedRepository.subscribeResult = SubscriptionResult.failed("连接超时");

        viewModel.subscribe(item);

        assertFalse(viewModel.getUiState().getValue().isSubscribed(item));
        assertEquals("订阅失败：连接超时", viewModel.getMessages().getValue().consume());
    }

    @Test
    public void invalidItemWithoutFeedUrlIsRejectedWithoutCallingRepository() {
        viewModel = create();
        DiscoverItem invalid = new DiscoverItem("x", "无源", "作者", "", "", "", "News", 0, 0);

        viewModel.subscribe(invalid);

        assertTrue(feedRepository.subscribedUrls.isEmpty());
        assertEquals("订阅地址无效", viewModel.getMessages().getValue().consume());
    }

    @Test
    public void directoryFailureExposesErrorAndMessage() {
        directory.result = DiscoverResult.failed("目录服务返回 HTTP 503");
        viewModel = create();

        DiscoverUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.hasError());
        assertTrue(state.isEmpty());
        assertEquals("目录服务返回 HTTP 503",
                viewModel.getMessages().getValue().consume());
    }

    @Test
    public void refreshRechecksAvailabilityBeforeRefreshing() {
        viewModel = create();
        settings.enabled = false;
        viewModel.refresh();

        DiscoverUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isDisabled());
        assertEquals(1, directory.requests.size());
        assertNull(state.getErrorMessage());
    }

    private static DiscoverItem item(String title) {
        return new DiscoverItem("id-" + title, title, "作者 " + title, "简介 " + title,
                "https://img.example.com/cover.jpg", "https://feeds.example.com/" + title + ".xml",
                "Technology", 12, 0);
    }
}
