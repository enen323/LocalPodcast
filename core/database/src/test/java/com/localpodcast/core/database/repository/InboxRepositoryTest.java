package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.LiveDataTestSupport;
import com.localpodcast.core.database.entity.InboxEntryEntity;
import com.localpodcast.core.model.InboxItem;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.network.HttpClientProvider;
import com.localpodcast.core.network.OkHttpFeedHttpClient;
import com.localpodcast.core.parser.FeedParser;
import com.localpodcast.core.parser.opml.OpmlParser;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 新节目收件箱单测：刷新入库、归档/撤销、基线、分页、级联与 OPML 导入口径。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class InboxRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final AtomicLong now = new AtomicLong(1_000L);

    private MockWebServer server;
    private OkHttpClient client;
    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private SubscriptionRepository subscriptions;
    private InboxRepositoryImpl inbox;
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
        subscriptions = new SubscriptionRepository(database, httpClient, parser, writeQueue, now::get);
        inbox = new InboxRepositoryImpl(database, writeQueue, now::get);
        opml = new OpmlRepositoryImpl(database, httpClient, parser, writeQueue, now::get);
    }

    @After
    public void tearDown() throws IOException {
        writeQueue.shutdown();
        database.close();
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void subscribeAddsInitialEpisodesToInboxAndRefreshAddsNewOnly() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        SubscriptionResult result = subscriptions.subscribe(server.url("/feed.xml").toString());
        assertTrue(result.isSubscribed());
        assertEquals(1, unreadCount());
        assertEquals("第一期", observeInbox(0, null).get(0).getEpisode().title);

        // 304 不新增
        server.enqueue(new MockResponse().setResponseCode(304));
        long feedId = database.feedDao().getAll().get(0).id;
        assertTrue(subscriptions.refreshFeed(feedId).isNotModified());
        assertEquals(1, unreadCount());

        // 同一内容重复 200 不新增
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        assertTrue(subscriptions.refreshFeed(feedId).isUpdated());
        assertEquals(1, unreadCount());

        // 新增两集
        now.set(2_000L);
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody(rss("ep-1", "第一期", "ep-2", "第二期", "ep-3", "第三期")));
        RefreshResult refreshed = subscriptions.refreshFeed(feedId);
        assertTrue(refreshed.isUpdated());
        assertEquals(2, refreshed.getNewEpisodeCount());
        assertEquals(3, unreadCount());
        assertEquals(3, observeInbox(0, null).size());
    }

    @Test
    public void archiveSingleAllAndRestoreWorkIndependentlyOfPlaybackProgress() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody(rss("ep-1", "第一期", "ep-2", "第二期", "ep-3", "第三期")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        List<InboxItem> items = observeInbox(0, null);
        assertEquals(3, items.size());
        long firstId = items.get(0).getEpisodeId();

        inbox.archive(firstId);
        assertEquals(2, unreadCount());
        assertEquals(2, observeInbox(0, null).size());

        // 播放进度与收件箱已读互相独立
        database.playbackProgressDao().upsert(progress(firstId));
        assertEquals(2, unreadCount());

        inbox.restore(firstId);
        assertEquals(3, unreadCount());

        inbox.archiveAll();
        assertEquals(0, unreadCount());
        assertTrue(observeInbox(0, null).isEmpty());
        assertNotNull(database.inboxDao().getUnreadFeedEpisodes());
        assertTrue(database.inboxDao().getUnreadFeedEpisodes().isEmpty());
    }

    @Test
    public void unsubscribeCascadesInboxEntries() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        long feedId = database.feedDao().getAll().get(0).id;
        assertEquals(1, unreadCount());

        assertTrue(subscriptions.unsubscribe(feedId));
        assertEquals(0, unreadCount());
        assertEquals(0, database.inboxDao().getUnreadFeedEpisodes().size());
    }

    @Test
    public void opmlImportDoesNotFillInbox() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        String url = server.url("/feed.xml").toString();
        String opmlXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<opml version=\"2.0\"><head><title>订阅</title></head><body>"
                + "<outline text=\"示例\" title=\"示例\" type=\"rss\" xmlUrl=\"" + url + "\"/>"
                + "</body></opml>";
        assertTrue(opml.importOpml(opmlXml).isSuccess());

        assertEquals(1, database.episodeDao().getIdsByFeed(database.feedDao().getAll().get(0).id).size());
        assertEquals(0, unreadCount());
    }

    @Test
    public void baselineFiltersOutEpisodesReceivedBeforeBaseline() throws Exception {
        now.set(1_000L);
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        assertEquals(1, unreadCount());

        inbox.setBaseline(2_000L);
        assertEquals(2_000L, inbox.getBaseline());
        inbox.archiveAll();

        now.set(3_000L);
        long feedId = database.feedDao().getAll().get(0).id;
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "ep-2", "第二期")));
        RefreshResult result = subscriptions.refreshFeed(feedId);
        assertEquals(1, result.getNewEpisodeCount());
        assertEquals(1, unreadCount());
        assertEquals("第二期", observeInbox(0, null).get(0).getEpisode().title);
    }

    @Test
    public void paginationAndFiltersHaveNoDuplicates() throws Exception {
        StringBuilder items = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            items.append("<item><title>第").append(i).append("期</title>")
                    .append("<guid isPermaLink=\"false\">ep-").append(i).append("</guid>")
                    .append("<pubDate>Tue, 03 Jun 200").append(i).append(" 11:05:30 GMT</pubDate>")
                    .append("</item>");
        }
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "<rss version=\"2.0\" xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\">"
                        + "<channel><title>示例播客</title>"
                        + "<itunes:category text=\"科技\"/>" + items + "</channel></rss>"));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        long feedId = database.feedDao().getAll().get(0).id;

        Set<Long> seen = new HashSet<>();
        for (int offset = 0; offset < 5; offset += 2) {
            List<InboxItem> page = observeInbox(0, null, 2, offset);
            for (InboxItem item : page) {
                assertTrue("分页出现重复：" + item.getEpisodeId(), seen.add(item.getEpisodeId()));
                assertEquals(feedId, item.getFeedId());
            }
        }
        assertEquals(5, seen.size());

        assertEquals(5, observeInbox(feedId, null).size());
        assertEquals(0, observeInbox(feedId + 99, null).size());
        assertEquals(5, observeInbox(0, "科技").size());
        assertEquals(0, observeInbox(0, "不存在的分类").size());
        assertEquals(0, observeInbox(0, com.localpodcast.core.model.Category.UNCLASSIFIED).size());

        // 无分类订阅的剧集归入“未分类”
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "<rss version=\"2.0\"><channel><title>无分类播客</title>"
                        + "<item><title>独立一期</title><guid isPermaLink=\"false\">p-1</guid>"
                        + "</item></channel></rss>"));
        subscriptions.subscribe(server.url("/plain.xml").toString());
        List<InboxItem> unclassified = observeInbox(0, com.localpodcast.core.model.Category.UNCLASSIFIED);
        assertEquals(1, unclassified.size());
        assertEquals("独立一期", unclassified.get(0).getEpisode().title);
    }

    @Test
    public void inboxEntryDirectInsertRespectsBaseline() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期")));
        subscriptions.subscribe(server.url("/feed.xml").toString());
        long episodeId = database.episodeDao().getIdsByFeed(
                database.feedDao().getAll().get(0).id).get(0);
        database.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM inbox_entries");
        assertEquals(0, database.inboxDao().getUnreadFeedEpisodes().size());

        database.inboxDao().insertIfEligible(episodeId, 2_000L, 100L);
        assertEquals(0, database.inboxDao().getUnreadFeedEpisodes().size());

        database.inboxDao().insertIfEligible(episodeId, 50L, 100L);
        assertEquals(1, database.inboxDao().getUnreadFeedEpisodes().size());
        assertFalse(database.inboxDao().getUnreadFeedEpisodes().isEmpty());
    }

    private int unreadCount() throws InterruptedException {
        Integer count = LiveDataTestSupport.awaitValue(inbox.observeUnreadCount());
        return count == null ? 0 : count;
    }

    private List<InboxItem> observeInbox(long feedId, String category) throws InterruptedException {
        return observeInbox(feedId, category, InboxRepositoryImpl.PAGE_SIZE, 0);
    }

    private List<InboxItem> observeInbox(long feedId, String category, int limit, int offset)
            throws InterruptedException {
        List<InboxItem> items = LiveDataTestSupport.awaitValue(
                inbox.observeInbox(feedId, category, limit, offset));
        return items == null ? java.util.Collections.emptyList() : items;
    }

    private static com.localpodcast.core.database.entity.PlaybackProgressEntity progress(long episodeId) {
        com.localpodcast.core.database.entity.PlaybackProgressEntity entity =
                new com.localpodcast.core.database.entity.PlaybackProgressEntity();
        entity.episodeId = episodeId;
        entity.positionMs = 1_000L;
        entity.durationMs = 10_000L;
        entity.completed = true;
        return entity;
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
