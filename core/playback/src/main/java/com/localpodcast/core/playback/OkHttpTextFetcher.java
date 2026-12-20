package com.localpodcast.core.playback;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 基于 OkHttp 的文本抓取实现：用于拉取章节 JSON 与字幕文件。
 */
public final class OkHttpTextFetcher implements TextFetcher {

    /** 单次抓取超时（秒）。 */
    public static final long TIMEOUT_SECONDS = 15L;

    private final OkHttpClient client;

    public OkHttpTextFetcher(OkHttpClient client) {
        this.client = client;
    }

    @Override
    public String fetchText(String url) {
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        Request request = new Request.Builder().url(url.trim()).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return null;
            }
            ResponseBody body = response.body();
            if (body == null) {
                return null;
            }
            return body.string();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** 供调用方设置独立超时。 */
    public static OkHttpClient withTimeout(OkHttpClient client, long timeoutSeconds) {
        return client.newBuilder()
                .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .build();
    }
}
