package com.localpodcast.core.network;

import com.localpodcast.core.model.FetchResult;

/**
 * 订阅源抓取客户端。
 *
 * <p>实现需支持条件请求（{@code If-None-Match} / {@code If-Modified-Since}）并区分
 * 200、304、HTTP 错误、超时与 IO 错误。
 */
public interface FeedHttpClient {

    /**
     * 抓取订阅源。
     *
     * @param url          订阅地址
     * @param etag         上次响应的 ETag，可为 null
     * @param lastModified 上次响应的 Last-Modified，可为 null
     * @return 抓取结果（不会抛异常）
     */
    FetchResult fetch(String url, String etag, String lastModified);
}
