package com.localpodcast.core.network.di;

import android.content.Context;

import com.localpodcast.core.model.repository.PodcastDirectory;
import com.localpodcast.core.network.DomesticPodcastDirectory;
import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.network.HttpClientProvider;
import com.localpodcast.core.network.OkHttpFeedHttpClient;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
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

    /** 播客发现目录：默认使用内置国内播客 RSS 精选，不依赖境外目录接口。 */
    @Provides
    @Singleton
    public static PodcastDirectory providePodcastDirectory(@ApplicationContext Context context) {
        return new DomesticPodcastDirectory(context);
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
