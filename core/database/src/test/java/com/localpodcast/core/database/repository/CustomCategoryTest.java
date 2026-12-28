package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.LiveDataTestSupport;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.CategoryTag;
import com.localpodcast.core.model.OpmlExportResult;
import com.localpodcast.core.network.HttpClientProvider;
import com.localpodcast.core.network.OkHttpFeedHttpClient;
import com.localpodcast.core.parser.FeedParser;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 自定义分类单测：来源隔离、刷新保留、重命名/删除与 OPML 往返。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CustomCategoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MockWebServer server;
    private OkHttpClient client;
    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private SubscriptionRepository subscriptions;
    private OpmlRepositoryImpl opml;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = HttpClientProvider.createFeedClient();
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        OkHttpFeedHttpClient httpClient = new OkHttpFeedHttpClient(client);
        FeedParser parser = new FeedParser();
        subscriptions = new SubscriptionRepository(database, httpClient, parser, writeQueue, () -> 1_000L);
        opml = new OpmlRepositoryImpl(database, httpClient, parser, writeQueue, () -> 1_000L);
    }

    @After
    public void tearDown() throws IOException {
        writeQueue.shutdown();
        database.close();
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void userCategoriesSurviveMultipleRefreshesAndSourceRemoval() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("科技")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        long feedId = database.feedDao().getAll().get(0).id;

        subscriptions.createCustomCategory("我的收藏");
        subscriptions.setUserCategories(feedId, Arrays.asList("我的收藏", "科技"));
        assertEquals(2, tags(feedId).size());
        assertTrue(hasOrigin(feedId, "科技", CategoryTag.ORIGIN_USER));

        // 连续刷新 3 次，用户分类不丢失
        for (int i = 0; i < 3; i++) {
            server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("科技")));
            subscriptions.refreshFeed(feedId);
        }
        assertTrue(hasOrigin(feedId, "我的收藏", CategoryTag.ORIGIN_USER));
        assertTrue(hasOrigin(feedId, "科技", CategoryTag.ORIGIN_USER));

        // 源中移除分类后，用户曾手动打过的同名标签仍保留
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        subscriptions.refreshFeed(feedId);
        List<String> categories = database.feedDao().getCategories(feedId);
        assertTrue(categories.contains("我的收藏"));
        assertTrue(categories.contains("科技"));
        assertEquals(2, categories.size());

        // 分类计数包含用户分类
        List<Category> observed = LiveDataTestSupport.awaitValue(subscriptions.observeCategories());
        assertTrue(observed.stream().anyMatch(c -> "我的收藏".equals(c.name) && c.feedCount == 1));
    }

    @Test
    public void deleteAndRenameCustomCategoryOnlyAffectUserTags() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("科技")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        long feedId = database.feedDao().getAll().get(0).id;

        subscriptions.createCustomCategory("自定义A");
        subscriptions.setUserCategories(feedId, Collections.singletonList("自定义A"));

        subscriptions.renameCustomCategory("自定义A", "自定义B");
        List<String> names = LiveDataTestSupport.awaitValue(subscriptions.observeCustomCategories());
        assertEquals(Collections.singletonList("自定义B"), names);
        assertTrue(hasOrigin(feedId, "自定义B", CategoryTag.ORIGIN_USER));
        assertFalse(database.feedDao().getCategories(feedId).contains("自定义A"));

        subscriptions.deleteCustomCategory("自定义B");
        assertTrue(LiveDataTestSupport.awaitValue(subscriptions.observeCustomCategories()).isEmpty());
        assertFalse(database.feedDao().getCategories(feedId).contains("自定义B"));
        // 源分类不受影响
        assertTrue(hasOrigin(feedId, "科技", CategoryTag.ORIGIN_FEED));
    }

    @Test
    public void renameIntoExistingCategoryMergesWithoutDuplicate() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("科技")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        long feedId = database.feedDao().getAll().get(0).id;

        subscriptions.createCustomCategory("旧名");
        subscriptions.createCustomCategory("新名");
        subscriptions.setUserCategories(feedId, Arrays.asList("旧名", "新名"));

        subscriptions.renameCustomCategory("旧名", "新名");
        assertEquals(1, tags(feedId).stream().filter(t -> "新名".equals(t.getName())).count());
        assertFalse(database.feedDao().getCategories(feedId).contains("旧名"));
    }

    @Test
    public void opmlExportImportRoundTripPreservesAllCategories() throws Exception {
        String feedUrl = server.url("/feed.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("科技")));
        subscriptions.subscribe(feedUrl);
        long feedId = database.feedDao().getAll().get(0).id;
        subscriptions.createCustomCategory("深度学习");
        subscriptions.setUserCategories(feedId, Collections.singletonList("深度学习"));

        OpmlExportResult exported = opml.exportOpml();
        assertTrue(exported.getXml().contains("深度学习"));
        assertTrue(exported.getXml().contains("科技"));

        // 清空订阅后导入 OPML，分类集合一致
        assertTrue(subscriptions.unsubscribe(feedId));
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("科技")));
        assertTrue(opml.importOpml(exported.getXml()).isSuccess());
        long importedId = database.feedDao().getAll().get(0).id;
        assertEquals(new java.util.HashSet<>(Arrays.asList("科技", "深度学习")),
                new java.util.HashSet<>(database.feedDao().getCategories(importedId)));
    }

    private List<CategoryTag> tags(long feedId) {
        return subscriptions.getCategoryTags(feedId);
    }

    private boolean hasOrigin(long feedId, String name, String origin) {
        for (CategoryTag tag : tags(feedId)) {
            if (name.equals(tag.getName()) && origin.equals(tag.getOrigin())) {
                return true;
            }
        }
        return false;
    }

    private static String rss(String... categories) {
        StringBuilder builder = new StringBuilder();
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<rss version=\"2.0\" xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\">")
                .append("<channel><title>示例播客</title><link>https://example.com/</link>");
        for (String category : categories) {
            builder.append("<itunes:category text=\"").append(category).append("\"/>");
        }
        builder.append("<item><title>第一期</title><guid isPermaLink=\"false\">ep-1</guid>"
                + "</item></channel></rss>");
        return builder.toString();
    }
}
