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

    /**
     * 订阅源抓取专用客户端：连接、读写与整体调用超时均为 15 秒。
     */
    public static OkHttpClient createFeedClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();
    }

    /**
     * 下载专用客户端：连接 15 秒、读取 30 秒，整体调用超时 30 分钟（长音频允许慢速下载）。
     */
    public static OkHttpClient createDownloadClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.MINUTES)
                .retryOnConnectionFailure(true)
                .build();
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
