package com.localpodcast.core.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.core.model.DiscoverResult;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/**
 * 播客目录客户端单测：分类搜索解析、热门榜单 + lookup、失败处理与请求参数约束。
 */
public class ItunesPodcastDirectoryTest {

    private MockWebServer server;
    private OkHttpClient client;
    private FakeSettings settings;
    private ItunesPodcastDirectory directory;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = HttpClientProvider.create();
        settings = new FakeSettings(server.url("/").toString());
        directory = new ItunesPodcastDirectory(client, settings, server.url("/").toString());
    }

    @After
    public void tearDown() throws IOException {
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void searchParsesDirectoryItemsAndSendsOnlyCategoryParameters() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("""
                {
                  "resultCount": 2,
                  "results": [
                    {
                      "collectionId": 470624027,
                      "collectionName": "TED Tech",
                      "artistName": "TED",
                      "description": "科技趋势访谈",
                      "artworkUrl600": "https://img.example.com/600.jpg",
                      "feedUrl": "https://feeds.example.com/ted-tech.xml",
                      "primaryGenreName": "Technology",
                      "trackCount": 327
                    },
                    {
                      "collectionName": "缺少订阅地址",
                      "artistName": "Unknown"
                    }
                  ]
                }
                """));

        DiscoverResult result = directory.fetch("TECHNOLOGY", 10);

        assertTrue(result.isSuccess());
        assertEquals(1, result.getItems().size());
        DiscoverItem item = result.getItems().get(0);
        assertEquals("TED Tech", item.getTitle());
        assertEquals("TED", item.getAuthor());
        assertEquals("科技趋势访谈", item.getDescription());
        assertEquals("https://feeds.example.com/ted-tech.xml", item.getFeedUrl());
        assertEquals("https://img.example.com/600.jpg", item.getImageUrl());
        assertEquals("Technology", item.getCategory());
        assertEquals(327, item.getEpisodeCount());

        RecordedRequest request = server.takeRequest();
        assertEquals("/search", request.getRequestUrl().encodedPath());
        assertEquals("technology", request.getRequestUrl().queryParameter("term"));
        assertEquals("podcast", request.getRequestUrl().queryParameter("media"));
        assertEquals("10", request.getRequestUrl().queryParameter("limit"));
        assertEquals("us", request.getRequestUrl().queryParameter("country"));
        // 不上传用户订阅或设备信息
        assertFalse(request.getRequestUrl().toString().contains("feed"));
        assertFalse(request.getRequestUrl().toString().contains("subscribe"));
    }

    @Test
    public void topChartResolvesFeedUrlsViaLookupAndKeepsRankOrder() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("""
                {
                  "feed": {
                    "results": [
                      {"id": "1200361736", "name": "The Daily", "artistName": "NYT",
                       "artworkUrl100": "https://img.example.com/daily.jpg",
                       "genres": [{"name": "News"}]},
                      {"id": "1322200189", "name": "Crime Junkie", "artistName": "Audiochuck",
                       "artworkUrl100": "https://img.example.com/crime.jpg",
                       "genres": [{"name": "True Crime"}]}
                    ]
                  }
                }
                """));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("""
                {
                  "results": [
                    {"collectionId": 1200361736, "collectionName": "The Daily",
                     "artistName": "The New York Times", "feedUrl": "https://feeds.example.com/daily.xml",
                     "trackCount": 2000, "primaryGenreName": "News"},
                    {"collectionId": 1322200189, "collectionName": "Crime Junkie",
                     "artistName": "Audiochuck", "feedUrl": "https://feeds.example.com/crime.xml",
                     "trackCount": 350, "primaryGenreName": "True Crime"}
                  ]
                }
                """));

        DiscoverResult result = directory.fetch("TOP", 2);

        assertTrue(result.isSuccess());
        assertEquals(2, result.getItems().size());
        assertEquals("The Daily", result.getItems().get(0).getTitle());
        assertEquals(1, result.getItems().get(0).getRank());
        assertEquals("https://feeds.example.com/daily.xml", result.getItems().get(0).getFeedUrl());
        assertEquals("Crime Junkie", result.getItems().get(1).getTitle());
        assertEquals(2, result.getItems().get(1).getRank());

        RecordedRequest chart = server.takeRequest();
        assertEquals("/api/v2/us/podcasts/top/2/podcasts.json",
                chart.getRequestUrl().encodedPath());
        RecordedRequest lookup = server.takeRequest();
        assertEquals("/lookup", lookup.getRequestUrl().encodedPath());
        assertNotNull(lookup.getRequestUrl().queryParameter("id"));
        assertTrue(lookup.getRequestUrl().queryParameter("id").contains("1200361736"));
    }

    @Test
    public void httpFailureReturnsFailedResult() {
        server.enqueue(new MockResponse().setResponseCode(503));

        DiscoverResult result = directory.fetch("NEWS", 5);

        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("503"));
    }

    @Test
    public void malformedJsonReturnsFailedResult() {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("not-json"));

        DiscoverResult result = directory.fetch("NEWS", 5);

        assertFalse(result.isSuccess());
        assertNotNull(result.getMessage());
    }

    @Test
    public void invalidDirectoryBaseUrlFailsWithoutRequest() {
        settings.baseUrl = "not-a-url";

        DiscoverResult result = directory.fetch("NEWS", 5);

        assertFalse(result.isSuccess());
        assertEquals(0, server.getRequestCount());
    }

    private static final class FakeSettings implements DiscoverSettingsRepository {
        private String baseUrl;
        private boolean enabled = true;
        private String country = DEFAULT_DIRECTORY_COUNTRY;

        FakeSettings(String baseUrl) {
            this.baseUrl = baseUrl;
        }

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
}
