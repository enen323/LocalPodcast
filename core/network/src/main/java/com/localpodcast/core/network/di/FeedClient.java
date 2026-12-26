package com.localpodcast.core.network.di;

import javax.inject.Qualifier;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * 标记专用于订阅源抓取的 OkHttp 客户端（15 秒超时）。
 */
@Qualifier
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface FeedClient {
}
