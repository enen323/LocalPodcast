package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.net.Uri;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.common.file.OpmlFileStore;
import com.localpodcast.core.download.DownloadWorkCanceller;
import com.localpodcast.core.download.NetworkAvailability;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.OpmlImportResult;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 订阅首页 ViewModel 单测：添加订阅、刷新错误、取消订阅、OPML 导入导出与分类筛选。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubscriptionsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeFeedRepository feedRepository;
    private FakeOpmlRepository opmlRepository;
    private OpmlFileStore fileStore;
    private DownloadWorkCanceller workCanceller;
    private FakeDiscoverSettings discoverSettings;
    private FakeNetworkAvailability networkAvailability;
    private SubscriptionsViewModel viewModel;

    @Before
    public void setUp() {
        feedRepository = new FakeFeedRepository();
        opmlRepository = new FakeOpmlRepository();
        fileStore = mock(OpmlFileStore.class);
        workCanceller = mock(DownloadWorkCanceller.class);
        discoverSettings = new FakeDiscoverSettings();
        networkAvailability = new FakeNetworkAvailability();
        viewModel = new SubscriptionsViewModel(feedRepository, opmlRepository, fileStore,
                workCanceller, discoverSettings, networkAvailability, Runnable::run);
        // 激活状态数据流：界面层通过观察该 LiveData 驱动渲染
        viewModel.getUiState().observeForever(state -> {
        });
    }

    @Test
    public void blankUrlIsRejectedWithoutTouchingTheRepository() {
        viewModel.addSubscription("   ");

        assertEquals("订阅地址不能为空", lastMessage());
        assertTrue(feedRepository.subscribedUrls.isEmpty());
    }

    @Test
    public void invalidUrlIsReportedWithReadableMessage() {
        feedRepository.subscribeResult = SubscriptionResult.invalidUrl("订阅地址无效，请使用 http/https 链接");

        viewModel.addSubscription("ftp://example.com/feed.xml");

        assertTrue(lastMessage().contains("http/https"));
        assertEquals(1, feedRepository.subscribedUrls.size());
    }

    @Test
    public void duplicateSubscriptionIsReported() {
        feedRepository.subscribeResult = SubscriptionResult.duplicate(7L);

        viewModel.addSubscription("https://example.com/feed.xml");

        assertEquals("该订阅已存在", lastMessage());
    }

    @Test
    public void successfulSubscriptionIsReported() {
        viewModel.addSubscription("https://example.com/feed.xml");

        assertEquals("订阅成功", lastMessage());
        assertEquals("https://example.com/feed.xml", feedRepository.subscribedUrls.get(0));
    }

    @Test
    public void refreshFailureExposesReadableErrorAndRetryEntry() {
        feedRepository.refreshAllResult = RefreshResult.failed("连接超时", 0);

        viewModel.refreshAll();

        SubscriptionsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("连接超时", state.getErrorMessage());
        assertTrue(state.canRetry());
        assertFalse(state.isRefreshing());
    }

    @Test
    public void refreshSuccessKeepsNoError() {
        feedRepository.refreshAllResult = RefreshResult.updated(200, 3, 0, 0, 0);

        viewModel.refreshAll();

        SubscriptionsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertNull(state.getErrorMessage());
        assertFalse(state.isRefreshing());
        assertEquals(1, feedRepository.refreshAllCalls);
    }

    @Test
    public void singleFeedRefreshIsForwardedToTheRepository() {
        viewModel.refreshFeed(42L);

        assertEquals(Collections.singletonList(42L), feedRepository.refreshedFeeds);
    }

    @Test
    public void unsubscribeCancelsDownloadsAndRemovesTheFeed() {
        feedRepository.episodeIds = new ArrayList<>(Arrays.asList(1L, 2L));

        viewModel.unsubscribe(9L);

        verify(workCanceller).cancelEpisodeDownloads(feedRepository.episodeIds);
        assertEquals(Collections.singletonList(9L), feedRepository.unsubscribedFeeds);
        assertEquals("已取消订阅", lastMessage());
    }

    @Test
    public void failedUnsubscribeIsReported() {
        feedRepository.unsubscribeResult = false;

        viewModel.unsubscribe(9L);

        assertEquals("取消订阅失败", lastMessage());
    }

    @Test
    public void importOpmlReportsAddedDuplicateAndFailedCounts() throws IOException {
        opmlRepository.importResult = OpmlImportResult.success(2, 3, 1, null);
        when(fileStore.readText(any())).thenReturn("<opml/>");

        viewModel.importOpml(Uri.parse("content://test/opml.xml"));

        assertEquals("导入完成：新增 2，重复跳过 3，失败 1", lastMessage());
        assertEquals("<opml/>", opmlRepository.lastImportedXml);
    }

    @Test
    public void invalidOpmlIsReportedWithoutChangingSubscriptions() throws IOException {
        opmlRepository.importResult = OpmlImportResult.error("不是 OPML 文档：根元素为 html");
        when(fileStore.readText(any())).thenReturn("<html/>");

        viewModel.importOpml(Uri.parse("content://test/bad.xml"));

        assertTrue(lastMessage().contains("导入失败"));
        assertTrue(feedRepository.subscribedUrls.isEmpty());
    }

    @Test
    public void unreadableFileIsReported() throws IOException {
        when(fileStore.readText(any())).thenThrow(new IOException("无法打开所选文件"));

        viewModel.importOpml(Uri.parse("content://test/opml.xml"));

        assertTrue(lastMessage().contains("读取文件失败"));
    }

    @Test
    public void exportOpmlProducesTheFileForSharing() throws IOException {
        File target = Files.createTempFile("opml-", ".opml").toFile();
        target.deleteOnExit();
        when(fileStore.writeExport(anyString())).thenReturn(target);

        viewModel.exportOpml();

        OpmlExportOutcome outcome = viewModel.getExportResults().getValue().consume();
        assertNotNull(outcome);
        assertEquals(target, outcome.getFile());
        assertEquals(1, outcome.getFeedCount());
    }

    @Test
    public void exportFailureIsReported() throws IOException {
        when(fileStore.writeExport(anyString())).thenThrow(new IOException("磁盘空间不足"));

        viewModel.exportOpml();

        assertTrue(lastMessage().contains("导出失败"));
        assertNull(viewModel.getExportResults().getValue());
    }

    @Test
    public void categoryFilterLimitsVisibleSubscriptions() {
        feedRepository.summaries.setValue(Arrays.asList(summary(1L, "科技"), summary(2L, "生活")));
        feedRepository.categories.setValue(Arrays.asList(new Category("科技", 1), new Category("生活", 1)));

        viewModel.selectCategory("科技");

        SubscriptionsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(2, state.getFeeds().size());
        assertEquals(1, state.getVisibleFeeds().size());
        assertEquals("科技", state.getSelectedCategory());
    }

    @Test
    public void selectingAllCategoriesRestoresEverySubscription() {
        feedRepository.summaries.setValue(Arrays.asList(summary(1L, "科技"), summary(2L, "生活")));

        viewModel.selectCategory("科技");
        viewModel.selectCategory(null);

        SubscriptionsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(2, state.getVisibleFeeds().size());
        assertNull(state.getSelectedCategory());
    }

    @Test
    public void emptySubscriptionListIsReported() {
        feedRepository.summaries.setValue(Collections.emptyList());

        SubscriptionsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isEmpty());
        assertFalse(state.isFilteredEmpty());
    }

    @Test
    public void discoverEntryIsVisibleOnlyWhenEnabledAndOnline() {
        discoverSettings.enabled = true;
        networkAvailability.connected = true;
        viewModel.refreshDiscoverAvailability();
        assertTrue(viewModel.getUiState().getValue().isDiscoverAvailable());

        networkAvailability.connected = false;
        viewModel.refreshDiscoverAvailability();
        assertFalse(viewModel.getUiState().getValue().isDiscoverAvailable());

        networkAvailability.connected = true;
        discoverSettings.enabled = false;
        viewModel.refreshDiscoverAvailability();
        assertFalse(viewModel.getUiState().getValue().isDiscoverAvailable());
    }

    @Test
    public void addingSubscriptionDoesNotWriteToDatabaseDirectly() throws IOException {
        viewModel.addSubscription("https://example.com/feed.xml");

        assertEquals(1, feedRepository.subscribedUrls.size());
        verify(fileStore, never()).writeExport(anyString());
    }

    private String lastMessage() {
        assertNotNull(viewModel.getMessages().getValue());
        String message = viewModel.getMessages().getValue().consume();
        assertNotNull(message);
        return message;
    }

    private static final class FakeDiscoverSettings implements DiscoverSettingsRepository {
        boolean enabled = true;
        String baseUrl = DEFAULT_DIRECTORY_BASE_URL;
        String country = DEFAULT_DIRECTORY_COUNTRY;

        @Override
        public boolean isDiscoverEnabled() {
            return enabled;
        }

        @Override
        public void setDiscoverEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        @Override
        public String getDirectoryBaseUrl() {
            return baseUrl;
        }

        @Override
        public void setDirectoryBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        @Override
        public String getDirectoryCountry() {
            return country;
        }

        @Override
        public void setDirectoryCountry(String country) {
            this.country = country;
        }
    }

    private static final class FakeNetworkAvailability implements NetworkAvailability {
        boolean connected = true;
        boolean unmetered = true;

        @Override
        public boolean isConnected() {
            return connected;
        }

        @Override
        public boolean isUnmetered() {
            return unmetered;
        }
    }

    private static FeedSummary summary(long id, String category) {
        Feed feed = new Feed();
        feed.id = id;
        feed.url = "https://example.com/" + id + ".xml";
        feed.title = "播客 " + id;
        feed.categories.add(category);
        return new FeedSummary(feed, 1, 1_000L);
    }
}
