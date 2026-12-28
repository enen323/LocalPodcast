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
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.FeedSourceEntity;
import com.localpodcast.core.model.FeedSource;
import com.localpodcast.core.model.FeedSourceResult;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 多 RSS 源管理与故障转移单测。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedSourceRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final AtomicLong now = new AtomicLong(1_000L);

    private MockWebServer server;
    private OkHttpClient client;
    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private SubscriptionRepository subscriptions;
    private FeedSourceRepositoryImpl sources;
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
        OkHttpFeedHttpClient http = new OkHttpFeedHttpClient(client);
        FeedParser parser = new FeedParser();
        subscriptions = new SubscriptionRepository(database, http, parser, writeQueue, now::get);
        sources = new FeedSourceRepositoryImpl(database, http, parser, writeQueue, now::get);
        opml = new OpmlRepositoryImpl(database, http, parser, writeQueue, now::get);
    }

    @After
    public void tearDown() throws IOException {
        writeQueue.shutdown();
        database.close();
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void subscribeSeedsPrimarySourceAndAddSourceValidatesWithoutCreatingFeed() {
        String primaryUrl = server.url("/primary.xml").toString();
        String backupUrl = server.url("/backup.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "primary")));
        assertEquals(SubscriptionResult.Status.SUBSCRIBED, subscriptions.subscribe(primaryUrl).getStatus());
        long feedId = database.feedDao().findByUrl(primaryUrl).id;
        assertEquals(1, sources.getSources(feedId).size());
        assertTrue(sources.getSources(feedId).get(0).isPrimary());

        // 非法地址与重复地址被拒绝
        assertEquals(FeedSourceResult.Status.INVALID_URL, sources.addSource(feedId, "ftp://bad").getStatus());
        assertEquals(FeedSourceResult.Status.DUPLICATE, sources.addSource(feedId, primaryUrl).getStatus());
        assertEquals(1, database.feedDao().getAll().size());

        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "backup")));
        FeedSourceResult result = sources.addSource(feedId, backupUrl);
        assertTrue(result.getMessage(), result.isSuccess());
        assertEquals(1, database.feedDao().getAll().size());
        assertEquals(2, sources.getSources(feedId).size());
        assertEquals(FeedSourceEntity.STATUS_STANDBY, sources.getSources(feedId).get(1).status);

        // 失效源被拒绝
        server.enqueue(new MockResponse().setResponseCode(500));
        assertEquals(FeedSourceResult.Status.FAILED,
                sources.addSource(feedId, server.url("/broken.xml").toString()).getStatus());
    }

    @Test
    public void primaryFailureFallsOverToStandbyWithoutDuplicateEpisodesOrInboxEntries() {
        String primaryUrl = server.url("/primary.xml").toString();
        String backupUrl = server.url("/backup.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "primary")));
        subscriptions.subscribe(primaryUrl);
        long feedId = database.feedDao().findByUrl(primaryUrl).id;
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "backup")));
        assertTrue(sources.addSource(feedId, backupUrl).isSuccess());
        assertEquals(1, inboxCount());

        // 主源失效，备源成功但给出不同 guid；按 enclosure/title+pubDate 去重
        now.set(2_000L);
        server.enqueue(new MockResponse().setResponseCode(500));
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody(rss("different-guid", "第一期", "backup")));
        RefreshResult result = subscriptions.refreshFeed(feedId);

        assertTrue(result.getMessage(), result.isUpdated());
        assertEquals(0, result.getNewEpisodeCount());
        assertEquals(backupUrl, result.getSwitchedSourceUrl());
        assertEquals(backupUrl, database.feedDao().findById(feedId).url);
        assertEquals(1, database.episodeDao().getByFeed(feedId).size());
        assertEquals(1, inboxCount());
        assertEquals(FeedSourceEntity.STATUS_ACTIVE, sources.getSources(feedId).get(0).status);
        assertEquals(primaryUrl, sources.getSources(feedId).get(1).url);

        // OPML 仅导出当前生效主源
        String opmlXml = opml.exportOpml().getXml();
        assertTrue(opmlXml.contains(backupUrl));
        assertFalse(opmlXml.contains(primaryUrl));
        List<com.localpodcast.core.model.OpmlEntry> entries = new OpmlParser().parse(opmlXml).getEntries();
        assertEquals(1, entries.size());
    }

    @Test
    public void failoverAddsGenuinelyNewEpisodeToInbox() {
        String primaryUrl = server.url("/primary.xml").toString();
        String backupUrl = server.url("/backup.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "primary")));
        subscriptions.subscribe(primaryUrl);
        long feedId = database.feedDao().findByUrl(primaryUrl).id;
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "backup")));
        sources.addSource(feedId, backupUrl);

        now.set(3_000L);
        server.enqueue(new MockResponse().setResponseCode(410));
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                rss("backup-2", "第一期", "backup", "backup-3", "第二期", "backup")));
        RefreshResult result = subscriptions.refreshFeed(feedId);

        assertTrue(result.isUpdated());
        assertEquals(1, result.getNewEpisodeCount());
        assertEquals(2, database.episodeDao().getByFeed(feedId).size());
        assertEquals(2, inboxCount());
        assertEquals("BROKEN", sources.getSources(feedId).get(1).status);
    }

    @Test
    public void manualSetPrimaryRemoveAndUnsubscribeCascade() {
        String primaryUrl = server.url("/primary.xml").toString();
        String backupUrl = server.url("/backup.xml").toString();
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "primary")));
        subscriptions.subscribe(primaryUrl);
        long feedId = database.feedDao().findByUrl(primaryUrl).id;
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "backup")));
        FeedSourceResult added = sources.addSource(feedId, backupUrl);
        assertTrue(added.isSuccess());
        List<FeedSource> before = sources.getSources(feedId);

        assertFalse(sources.removeSource(feedId, before.get(0).id)); // 主源不可删
        assertTrue(sources.setPrimarySource(feedId, added.getSourceId()));
        assertEquals(backupUrl, database.feedDao().findById(feedId).url);
        assertTrue(sources.removeSource(feedId, before.get(0).id));

        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss("ep-1", "第一期", "backup")));
        assertTrue(sources.testSource(feedId, added.getSourceId()).isSuccess());
        assertNotNull(sources.getSources(feedId).get(0).lastSuccessAt);

        assertTrue(subscriptions.unsubscribe(feedId));
        assertEquals(0, database.feedSourceDao().getByFeed(feedId).size());
    }

    private int inboxCount() {
        return database.inboxDao().countUnread();
    }

    private static String rss(String... guidTitleHost) {
        StringBuilder builder = new StringBuilder();
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<rss version=\"2.0\"><channel><title>示例播客</title>");
        for (int i = 0; i < guidTitleHost.length; i += 3) {
            String guid = guidTitleHost[i];
            String title = guidTitleHost[i + 1];
            String host = guidTitleHost[i + 2];
            builder.append("<item><title>").append(title).append("</title>")
                    .append("<guid isPermaLink=\"false\">").append(guid).append("</guid>")
                    .append("<pubDate>Tue, 03 Jun 2008 11:05:30 GMT</pubDate>")
                    .append("<enclosure url=\"https://example.com/").append(host).append('/')
                    .append(title).append(".mp3\" type=\"audio/mpeg\" length=\"1\"/>")
                    .append("</item>");
        }
        builder.append("</channel></rss>");
        return builder.toString();
    }
}
