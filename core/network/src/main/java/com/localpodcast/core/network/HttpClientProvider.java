package com.localpodcast.core.network;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;

/**
 * OkHttp 客户端工厂。
 *
 * <p>M0 骨架：只提供统一的超时与重试配置；条件请求（ETag / Last-Modified）
 * 与 Range 下载器在 M1 / M5 补齐。
 */
public final class HttpClientProvider {

    private HttpClientProvider() {
    }

    public static OkHttpClient create() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();
    }
}
