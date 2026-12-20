package com.localpodcast.core.network.di;

import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.network.HttpClientProvider;
import com.localpodcast.core.network.OkHttpFeedHttpClient;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * 提供全局共享的网络客户端。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class NetworkModule {

    /**
     * 占位基地址：订阅源抓取使用绝对地址，该基地址仅用于占位。
     */
    public static final String PLACEHOLDER_BASE_URL = "https://example.com/";

    private NetworkModule() {
    }

    @Provides
    @Singleton
    public static OkHttpClient provideOkHttpClient() {
        return HttpClientProvider.create();
    }

    /** 订阅源抓取客户端（15 秒超时）。 */
    @Provides
    @Singleton
    @FeedClient
    public static OkHttpClient provideFeedOkHttpClient() {
        return HttpClientProvider.createFeedClient();
    }

    @Provides
    @Singleton
    public static FeedHttpClient provideFeedHttpClient(@FeedClient OkHttpClient feedClient) {
        return new OkHttpFeedHttpClient(feedClient);
    }

    @Provides
    @Singleton
    public static Retrofit provideRetrofit(OkHttpClient client) {
        return new Retrofit.Builder()
                .baseUrl(PLACEHOLDER_BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }
}
