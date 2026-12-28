package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.LiveDataTestSupport;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.entity.QueueItemEntity;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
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
import java.util.ArrayList;
import java.util.Locale;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/**
 * 订阅仓库单测：添加订阅、条件刷新、增量写入、失败保留旧数据与并发单飞（SUB-05/06/07）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubscriptionRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final AtomicLong now = new AtomicLong(1_000L);

    private String feedUrl;

    private MockWebServer server;
    private OkHttpClient client;
    private AppDatabase database;
    private SubscriptionRepository repository;
    private SerialWriteQueue writeQueue;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        feedUrl = server.url("/feed.xml").toString();
        client = HttpClientProvider.createFeedClient();
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        repository = new SubscriptionRepository(database, new OkHttpFeedHttpClient(client),
                new FeedParser(), writeQueue, now::get);
    }

    @After
    public void tearDown() throws IOException {
        writeQueue.shutdown();
        database.close();
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    // ------------------------------------------------------------ 添加订阅

    @Test
    public void subscribeFetchesParsesAndStoresEpisodes() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));

        SubscriptionResult result = repository.subscribe(feedUrl);

        assertTrue(result.isSubscribed());
        FeedEntity feed = database.feedDao().findByUrl(feedUrl);
        assertNotNull(feed);
        assertEquals("示例播客", feed.title);
        assertEquals(1, database.episodeDao().getByFeed(feed.id).size());
        assertEquals("第一期", database.episodeDao().getByFeed(feed.id).get(0).title);
        assertNotNull(feed.lastSuccessAt);
        assertNull(feed.lastError);
    }

    @Test
    public void subscribeStoresCategories() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));

        repository.subscribe(feedUrl);

        FeedEntity feed = database.feedDao().findByUrl(feedUrl);
        List<String> categories = database.feedDao().getCategories(feed.id);
        assertTrue(categories.contains("科技"));
    }

    @Test
    public void duplicateSubscriptionIsRejected() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);

        SubscriptionResult second = repository.subscribe(upperCaseHost(feedUrl));

        assertTrue(second.isDuplicate());
        assertEquals(1, database.feedDao().getAll().size());
        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void blankUrlIsRejected() {
        SubscriptionResult result = repository.subscribe("   ");

        assertTrue(result.isInvalidUrl());
        assertEquals(0, database.feedDao().getAll().size());
    }

    @Test
    public void nonHttpUrlIsRejected() {
        SubscriptionResult result = repository.subscribe("ftp://example.com/feed.xml");

        assertTrue(result.isInvalidUrl());
        assertEquals(0, database.feedDao().getAll().size());
    }

    @Test
    public void failedFetchRecordsErrorWithoutEpisodes() {
        server.enqueue(new MockResponse().setResponseCode(500));

        SubscriptionResult result = repository.subscribe(feedUrl);

        assertTrue(result.isFailed());
        FeedEntity feed = database.feedDao().findByUrl(feedUrl);
        assertNotNull(feed);
        assertNotNull(feed.lastError);
        assertEquals(0, database.episodeDao().getByFeed(feed.id).size());
    }

    // ------------------------------------------------------------ 增量刷新

    @Test
    public void refreshSendsConditionalHeaders() throws InterruptedException {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setHeader("ETag", "\"etag-1\"")
                .setHeader("Last-Modified", "Tue, 03 Jun 2008 11:05:30 GMT")
                .setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);

        server.enqueue(new MockResponse().setResponseCode(304));
        RefreshResult result = repository.refreshFeed(database.feedDao().findByUrl(feedUrl).id);

        assertTrue(result.isNotModified());
        RecordedRequest request = server.takeRequest();
        assertNull(request.getHeader("If-None-Match"));
        RecordedRequest second = server.takeRequest();
        assertEquals("\"etag-1\"", second.getHeader("If-None-Match"));
        assertEquals("Tue, 03 Jun 2008 11:05:30 GMT", second.getHeader("If-Modified-Since"));
    }

    @Test
    public void notModifiedOnlyUpdatesSuccessTime() {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setHeader("ETag", "\"etag-1\"")
                .setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;
        EpisodeEntity episode = database.episodeDao().getByFeed(feedId).get(0);

        server.enqueue(new MockResponse().setResponseCode(304));
        RefreshResult result = repository.refreshFeed(feedId);

        assertTrue(result.isNotModified());
        assertEquals(1, database.episodeDao().getByFeed(feedId).size());
        assertNotNull(database.feedDao().findById(feedId).lastSuccessAt);
        assertEquals(episode.guid, database.episodeDao().getByFeed(feedId).get(0).guid);
    }

    @Test
    public void refreshInsertsNewEpisodesAndKeepsLocalState() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;
        EpisodeEntity first = database.episodeDao().getByFeed(feedId).get(0);
        first.favorite = true;
        database.episodeDao().update(first);
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = first.id;
        progress.positionMs = 42_000L;
        progress.durationMs = 100_000L;
        database.playbackProgressDao().upsert(progress);
        QueueItemEntity queueItem = new QueueItemEntity();
        queueItem.episodeId = first.id;
        queueItem.position = 0;
        database.queueDao().insert(queueItem);

        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "ep-2", "第二期")));
        RefreshResult result = repository.refreshFeed(feedId);

        assertTrue(result.isUpdated());
        assertEquals(1, result.getNewEpisodeCount());
        assertEquals(2, database.episodeDao().getByFeed(feedId).size());
        EpisodeEntity updated = database.episodeDao().findByGuid(feedId, "ep-1");
        assertTrue(updated.favorite);
        assertEquals(42_000L, database.playbackProgressDao().findByEpisode(first.id).positionMs);
        assertNotNull(database.queueDao().findByEpisode(first.id));
    }

    @Test
    public void refreshMarksMissingEpisodesAsNotInFeed() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "ep-2", "第二期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;

        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        RefreshResult result = repository.refreshFeed(feedId);

        assertTrue(result.isUpdated());
        assertEquals(1, result.getMissingEpisodeCount());
        EpisodeEntity missing = database.episodeDao().findByGuid(feedId, "ep-2");
        assertNotNull(missing);
        assertFalse(missing.inFeed);
    }

    @Test
    public void refreshFailureKeepsOldDataAndRecordsError() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;

        server.enqueue(new MockResponse().setResponseCode(500));
        RefreshResult result = repository.refreshFeed(feedId);

        assertTrue(result.isFailed());
        assertEquals(1, database.episodeDao().getByFeed(feedId).size());
        FeedEntity feed = database.feedDao().findById(feedId);
        assertNotNull(feed.lastError);
        assertEquals("HTTP 500", feed.lastError);
    }

    @Test
    public void brokenFeedKeepsOldDataAndRecordsError() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;

        server.enqueue(new MockResponse().setResponseCode(200).setBody("<rss><channel><title>损坏"));
        RefreshResult result = repository.refreshFeed(feedId);

        assertTrue(result.isFailed());
        assertEquals(1, database.episodeDao().getByFeed(feedId).size());
        assertNotNull(database.feedDao().findById(feedId).lastError);
    }

    @Test
    public void concurrentRefreshOfSameFeedIssuesSingleRequest() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody(rss("ep-1", "第一期")).setBodyDelay(1000, TimeUnit.MILLISECONDS));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<RefreshResult> results = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                ready.countDown();
                start.await();
                RefreshResult result = repository.refreshFeed(feedId);
                synchronized (results) {
                    results.add(result);
                }
                return null;
            });
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        executor.shutdown();
        boolean terminated = executor.awaitTermination(15, TimeUnit.SECONDS);
        assertTrue("未结束，请求数=" + server.getRequestCount(), terminated);

        // 订阅请求 1 次 + 合并后的刷新请求 1 次
        assertEquals(2, server.getRequestCount());
        assertEquals(2, results.size());
        assertTrue(results.get(0).isUpdated());
        assertTrue(results.get(1).isUpdated());
    }

    // ------------------------------------------------------------ 取消订阅

    @Test
    public void unsubscribeRemovesFeedAndRelatedRows() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;
        EpisodeEntity episode = database.episodeDao().getByFeed(feedId).get(0);
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episode.id;
        database.playbackProgressDao().upsert(progress);

        assertTrue(repository.unsubscribe(feedId));

        assertNull(database.feedDao().findById(feedId));
        assertEquals(0, database.episodeDao().getByFeed(feedId).size());
        assertNull(database.playbackProgressDao().findByEpisode(episode.id));
    }

    // ------------------------------------------------------------ 健康检查与通知开关

    @Test
    public void consecutiveFailuresEscalateToBrokenAndSuccessResetsHealth() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;

        for (int i = 1; i <= 3; i++) {
            server.enqueue(new MockResponse().setResponseCode(500));
            repository.refreshFeed(feedId);
            FeedEntity feed = database.feedDao().findById(feedId);
            assertEquals(i, feed.consecutiveFailures);
            assertEquals("SERVER_ERROR", feed.lastErrorType);
        }
        assertEquals(com.localpodcast.core.model.FeedHealth.Status.BROKEN,
                com.localpodcast.core.model.FeedHealth.statusOf(
                        database.feedDao().findById(feedId).consecutiveFailures));

        server.enqueue(new MockResponse().setResponseCode(304));
        assertTrue(repository.refreshFeed(feedId).isNotModified());
        FeedEntity recovered = database.feedDao().findById(feedId);
        assertEquals(0, recovered.consecutiveFailures);
        assertNull(recovered.lastErrorType);
        assertNotNull(recovered.lastHealthCheckAt);
    }

    @Test
    public void parseFailureIsRecordedAsMalformedAndNotifyEnabledIsPersisted() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        long feedId = database.feedDao().findByUrl(feedUrl).id;

        repository.setNotifyEnabled(feedId, true);
        assertTrue(database.feedDao().findById(feedId).notifyEnabled);
        assertEquals(1, database.feedDao().getNotifyEnabled().size());

        server.enqueue(new MockResponse().setResponseCode(200).setBody("<rss><channel><title>损坏"));
        assertTrue(repository.refreshFeed(feedId).isFailed());
        assertEquals("MALFORMED", database.feedDao().findById(feedId).lastErrorType);
        assertEquals(1, database.feedDao().findById(feedId).consecutiveFailures);
    }

    // ------------------------------------------------------------ 分类与刷新范围

    @Test
    public void categoriesIncludeUncategorizedForFeedsWithoutCategory() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        String plainUrl = server.url("/plain.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("<rss version=\"2.0\"><channel><title>无分类播客</title>"
                        + "<item><title>一期</title><guid>p-1</guid></item></channel></rss>"));
        repository.subscribe(plainUrl);

        List<Category> categories = LiveDataTestSupport.awaitValue(repository.observeCategories());

        assertNotNull(categories);
        assertEquals(2, categories.size());
        Category technology = null;
        Category uncategorized = null;
        for (Category category : categories) {
            if ("科技".equals(category.name)) {
                technology = category;
            } else if (Category.UNCLASSIFIED.equals(category.name)) {
                uncategorized = category;
            }
        }
        assertNotNull(technology);
        assertEquals(1, technology.feedCount);
        assertNotNull(uncategorized);
        assertEquals(1, uncategorized.feedCount);
    }

    @Test
    public void feedsCanBeFilteredByCategory() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        String plainUrl = server.url("/plain.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("<rss version=\"2.0\"><channel><title>无分类播客</title>"
                        + "<item><title>一期</title><guid>p-1</guid></item></channel></rss>"));
        repository.subscribe(plainUrl);

        List<Feed> technology = LiveDataTestSupport.awaitValue(
                repository.observeFeedsByCategory("科技"));
        List<Feed> uncategorized = LiveDataTestSupport.awaitValue(
                repository.observeFeedsByCategory(Category.UNCLASSIFIED));

        assertEquals(1, technology.size());
        assertEquals(feedUrl, technology.get(0).url);
        assertEquals(1, uncategorized.size());
        assertEquals(plainUrl, uncategorized.get(0).url);
    }

    @Test
    public void refreshAllOnlyRefreshesKeepUpdatedFeeds() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        repository.subscribe(feedUrl);
        String pausedUrl = server.url("/paused.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-2", "第二期")));
        repository.subscribe(pausedUrl);
        long pausedId = database.feedDao().findByUrl(pausedUrl).id;
        repository.setKeepUpdated(pausedId, false);

        now.set(2_000L);
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        RefreshResult result = repository.refreshAll();

        assertTrue(result.isUpdated());
        assertEquals(Long.valueOf(2_000L), database.feedDao().findByUrl(feedUrl).lastFetchedAt);
        assertEquals(Long.valueOf(1_000L), database.feedDao().findByUrl(pausedUrl).lastFetchedAt);
    }

    // ------------------------------------------------------------ 工具

    /** 只把主机名转成大写，验证规范化后仍视为同一个订阅。 */
    private static String upperCaseHost(String url) {
        int schemeEnd = url.indexOf("://");
        int pathStart = url.indexOf('/', schemeEnd + 3);
        return url.substring(0, schemeEnd + 3)
                + url.substring(schemeEnd + 3, pathStart).toUpperCase(Locale.ROOT)
                + url.substring(pathStart);
    }

    private static String rss(String... guidAndTitlePairs) {
        StringBuilder builder = new StringBuilder();
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<rss version=\"2.0\" xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\">")
                .append("<channel><title>示例播客</title><link>https://example.com/</link>")
                .append("<itunes:category text=\"科技\"/>");
        for (int i = 0; i < guidAndTitlePairs.length; i += 2) {
            builder.append("<item><title>").append(guidAndTitlePairs[i + 1]).append("</title>")
                    .append("<guid isPermaLink=\"false\">").append(guidAndTitlePairs[i]).append("</guid>")
                    .append("<pubDate>Tue, 03 Jun 2008 11:05:30 GMT</pubDate>")
                    .append("<enclosure url=\"https://example.com/").append(guidAndTitlePairs[i])
                    .append(".mp3\" type=\"audio/mpeg\" length=\"1\"/>")
                    .append("<itunes:duration>00:01:00</itunes:duration></item>");
        }
        builder.append("</channel></rss>");
        return builder.toString();
    }
}
