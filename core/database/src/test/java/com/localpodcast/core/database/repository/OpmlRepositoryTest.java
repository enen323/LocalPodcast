package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.model.OpmlEntry;
import com.localpodcast.core.model.OpmlExportResult;
import com.localpodcast.core.model.OpmlImportResult;
import com.localpodcast.core.network.HttpClientProvider;
import com.localpodcast.core.network.OkHttpFeedHttpClient;
import com.localpodcast.core.parser.FeedParser;
import com.localpodcast.core.parser.opml.OpmlParser;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * OPML 导入导出单测（SUB-09 / SUB-10）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OpmlRepositoryTest {

    private MockWebServer server;
    private OkHttpClient client;
    private AppDatabase database;
    private OpmlRepositoryImpl repository;
    private SerialWriteQueue writeQueue;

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
        repository = new OpmlRepositoryImpl(database, new OkHttpFeedHttpClient(client),
                new FeedParser(), writeQueue, () -> 1_000L);
    }

    @After
    public void tearDown() throws IOException {
        writeQueue.shutdown();
        database.close();
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void importCountsAddedDuplicatesAndFailures() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        server.enqueue(new MockResponse().setResponseCode(500));

        String opml = opml(server.url("/a.xml").toString(), server.url("/b.xml").toString(),
                server.url("/c.xml").toString());
        OpmlImportResult result = repository.importOpml(opml);

        assertTrue(result.isSuccess());
        assertEquals(2, result.getImportedCount());
        assertEquals(0, result.getDuplicateCount());
        assertEquals(1, result.getFailedCount());
        assertEquals(2, database.feedDao().getAll().size());
    }

    @Test
    public void duplicateEntriesAreSkipped() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        String url = server.url("/a.xml").toString();

        OpmlImportResult result = repository.importOpml(opml(url, url));

        assertTrue(result.isSuccess());
        assertEquals(1, result.getImportedCount());
        assertEquals(1, result.getDuplicateCount());
        assertEquals(1, database.feedDao().getAll().size());
    }

    @Test
    public void alreadySubscribedFeedIsCountedAsDuplicate() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        String url = server.url("/a.xml").toString();
        repository.importOpml(opml(url));

        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        OpmlImportResult result = repository.importOpml(opml(url));

        assertEquals(0, result.getImportedCount());
        assertEquals(1, result.getDuplicateCount());
        assertEquals(1, database.feedDao().getAll().size());
    }

    @Test
    public void invalidOpmlDoesNotChangeSubscriptions() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        repository.importOpml(opml(server.url("/a.xml").toString()));
        int before = database.feedDao().getAll().size();

        OpmlImportResult result = repository.importOpml("<not-opml><body></body></not-opml>");

        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
        assertEquals(before, database.feedDao().getAll().size());
    }

    @Test
    public void brokenXmlOpmlIsRejected() {
        OpmlImportResult result = repository.importOpml("<opml><body><outline");

        assertFalse(result.isSuccess());
        assertEquals(0, database.feedDao().getAll().size());
    }

    @Test
    public void exportContainsAllSubscriptionsAndCanBeImportedAgain() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        repository.importOpml(opml(server.url("/a.xml").toString()));

        OpmlExportResult exported = repository.exportOpml();

        assertEquals(1, exported.getFeedCount());
        assertTrue(exported.getXml().contains("<opml version=\"2.0\">"));
        assertTrue(exported.getXml().contains("xmlUrl="));

        List<OpmlEntry> entries = new OpmlParser().parse(exported.getXml()).getEntries();
        assertEquals(1, entries.size());
        assertEquals(server.url("/a.xml").toString(), entries.get(0).xmlUrl);
    }

    @Test
    public void exportImportRoundTripKeepsSameUrlSet() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        String first = server.url("/a.xml").toString();
        String second = server.url("/b.xml").toString();
        repository.importOpml(opml(first, second));

        Set<String> before = new HashSet<>();
        for (com.localpodcast.core.database.entity.FeedEntity feed : database.feedDao().getAll()) {
            before.add(feed.url);
        }
        OpmlExportResult exported = repository.exportOpml();

        Set<String> after = new HashSet<>();
        for (OpmlEntry entry : new OpmlParser().parse(exported.getXml()).getEntries()) {
            after.add(entry.xmlUrl);
        }
        assertEquals(before, after);
    }

    @Test
    public void exportKeepsTitleAndCategories() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(rss()));
        repository.importOpml(opml(server.url("/a.xml").toString()));

        OpmlExportResult exported = repository.exportOpml();

        assertTrue(exported.getXml().contains("示例播客"));
        assertTrue(exported.getXml().contains("category="));
    }

    private static String opml(String... urls) {
        List<String> outlines = new ArrayList<>();
        for (String url : urls) {
            outlines.add("<outline text=\"示例\" title=\"示例\" type=\"rss\" xmlUrl=\"" + url
                    + "\" htmlUrl=\"https://example.com/\" category=\"科技\"/>");
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<opml version=\"2.0\"><head><title>订阅</title></head><body>"
                + String.join("", outlines) + "</body></opml>";
    }

    private static String rss() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\" xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\">"
                + "<channel><title>示例播客</title><link>https://example.com/</link>"
                + "<itunes:category text=\"科技\"/>"
                + "<item><title>第一期</title><guid isPermaLink=\"false\">ep-1</guid>"
                + "<enclosure url=\"https://example.com/1.mp3\" type=\"audio/mpeg\"/></item>"
                + "</channel></rss>";
    }
}
