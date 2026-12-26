package com.localpodcast.core.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.IOException;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * 验证锁定的 OkHttp / MockWebServer 版本组合可以正常发起请求。
 */
public class HttpClientProviderTest {

    private MockWebServer server;
    private OkHttpClient client;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = HttpClientProvider.create();
    }

    @After
    public void tearDown() throws IOException {
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void getRequestReturnsResponseBody() throws IOException {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("pong"));

        Request request = new Request.Builder().url(server.url("/ping")).build();
        try (Response response = client.newCall(request).execute()) {
            assertEquals(200, response.code());
            ResponseBody body = response.body();
            assertNotNull(body);
            assertEquals("pong", body.string());
        }
    }

    @Test
    public void responseCodeIsPropagated() throws IOException {
        server.enqueue(new MockResponse().setResponseCode(404).setBody("missing"));

        Request request = new Request.Builder().url(server.url("/missing")).build();
        try (Response response = client.newCall(request).execute()) {
            assertEquals(404, response.code());
        }
    }
}
