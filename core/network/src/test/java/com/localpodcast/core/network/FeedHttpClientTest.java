package com.localpodcast.core.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.common.error.ErrorType;
import com.localpodcast.core.model.FetchResult;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/**
 * 订阅源抓取客户端单测：条件请求头、200/304/HTTP 错误/超时与并发单飞。
 */
public class FeedHttpClientTest {

    private MockWebServer server;
    private OkHttpClient client;
    private OkHttpFeedHttpClient feedHttpClient;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = HttpClientProvider.createFeedClient();
        feedHttpClient = new OkHttpFeedHttpClient(client);
    }

    @After
    public void tearDown() throws IOException {
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void successfulFetchReturnsBodyAndValidators() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("ETag", "\"etag-1\"")
                .setHeader("Last-Modified", "Tue, 03 Jun 2008 11:05:30 GMT")
                .setBody("<rss></rss>"));

        FetchResult result = feedHttpClient.fetch(server.url("/feed.xml").toString(), null, null);

        assertTrue(result.isSuccess());
        assertEquals(200, result.getHttpCode());
        assertEquals("<rss></rss>", new String(result.getBody()));
        assertEquals("\"etag-1\"", result.getEtag());
        assertEquals("Tue, 03 Jun 2008 11:05:30 GMT", result.getLastModified());
    }

    @Test
    public void conditionalHeadersAreSent() throws InterruptedException {
        server.enqueue(new MockResponse().setResponseCode(304));

        feedHttpClient.fetch(server.url("/feed.xml").toString(), "\"etag-1\"",
                "Tue, 03 Jun 2008 11:05:30 GMT");

        RecordedRequest request = server.takeRequest();
        assertEquals("\"etag-1\"", request.getHeader("If-None-Match"));
        assertEquals("Tue, 03 Jun 2008 11:05:30 GMT", request.getHeader("If-Modified-Since"));
    }

    @Test
    public void conditionalHeadersAreOmittedWhenNoValidators() throws InterruptedException {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("ok"));

        feedHttpClient.fetch(server.url("/feed.xml").toString(), null, null);

        RecordedRequest request = server.takeRequest();
        assertEquals(null, request.getHeader("If-None-Match"));
        assertEquals(null, request.getHeader("If-Modified-Since"));
    }

    @Test
    public void notModifiedResponseIsReported() {
        server.enqueue(new MockResponse().setResponseCode(304));

        FetchResult result = feedHttpClient.fetch(server.url("/feed.xml").toString(), "\"etag\"", null);

        assertTrue(result.isNotModified());
        assertEquals(304, result.getHttpCode());
    }

    @Test
    public void notFoundReturnsPermanentHttpError() {
        server.enqueue(new MockResponse().setResponseCode(404).setBody("missing"));

        FetchResult result = feedHttpClient.fetch(server.url("/missing.xml").toString(), null, null);

        assertTrue(result.isError());
        assertEquals(404, result.getHttpCode());
        assertEquals(ErrorType.HTTP, result.getErrorType());
        assertFalse(result.isRetryable());
        assertNotNull(result.getErrorMessage());
    }

    @Test
    public void serverErrorIsRetryable() {
        server.enqueue(new MockResponse().setResponseCode(500));

        FetchResult result = feedHttpClient.fetch(server.url("/feed.xml").toString(), null, null);

        assertTrue(result.isError());
        assertEquals(500, result.getHttpCode());
        assertTrue(result.isRetryable());
    }

    @Test
    public void timeoutIsReportedAsTimeoutError() {
        OkHttpClient shortTimeoutClient = new OkHttpClient.Builder()
                .connectTimeout(300, TimeUnit.MILLISECONDS)
                .readTimeout(300, TimeUnit.MILLISECONDS)
                .callTimeout(300, TimeUnit.MILLISECONDS)
                .build();
        OkHttpFeedHttpClient shortTimeoutClientWrapper = new OkHttpFeedHttpClient(shortTimeoutClient);
        server.enqueue(new MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE));

        FetchResult result = shortTimeoutClientWrapper.fetch(server.url("/feed.xml").toString(), null, null);

        assertTrue(result.isError());
        assertEquals(ErrorType.TIMEOUT, result.getErrorType());
        assertTrue(result.isRetryable());
        shortTimeoutClient.dispatcher().executorService().shutdown();
    }

    @Test
    public void connectionFailureIsReportedAsIoError() {
        server.enqueue(new MockResponse()
                .setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AT_START));

        FetchResult result = feedHttpClient.fetch(server.url("/feed.xml").toString(), null, null);

        assertTrue(result.isError());
        assertNotNull(result.getErrorType());
    }

    @Test
    public void concurrentFetchesOfSameUrlIssueSingleRequest() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("payload").setBodyDelay(300, TimeUnit.MILLISECONDS));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        FetchResult[] results = new FetchResult[2];
        for (int i = 0; i < 2; i++) {
            final int index = i;
            executor.submit(() -> {
                start.await();
                results[index] = feedHttpClient.fetch(server.url("/feed.xml").toString(), null, null);
                return null;
            });
        }
        start.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));

        assertEquals(1, server.getRequestCount());
        assertTrue(results[0].isSuccess());
        assertTrue(results[1].isSuccess());
        assertEquals("payload", new String(results[1].getBody()));
    }

    @Test
    public void feedClientUsesFifteenSecondTimeout() {
        OkHttpClient feedClient = HttpClientProvider.createFeedClient();

        assertEquals(15_000, feedClient.connectTimeoutMillis());
        assertEquals(15_000, feedClient.readTimeoutMillis());
        assertEquals(15_000, feedClient.writeTimeoutMillis());
        assertEquals(15_000, feedClient.callTimeoutMillis());
        feedClient.dispatcher().executorService().shutdown();
    }

    @Test
    public void blankUrlIsRejectedWithoutRequest() {
        FetchResult result = feedHttpClient.fetch("  ", null, null);

        assertTrue(result.isError());
        assertEquals(ErrorType.VALIDATION, result.getErrorType());
        assertEquals(0, server.getRequestCount());
    }
}
