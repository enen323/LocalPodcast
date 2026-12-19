package com.localpodcast.core.network.di;

import com.localpodcast.core.network.HttpClientProvider;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import javax.inject.Singleton;

/**
 * 提供全局共享的网络客户端。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class NetworkModule {

    /**
     * M0 占位基地址；M1 引入真实服务后替换。
     */
    public static final String PLACEHOLDER_BASE_URL = "https://example.com/";

    private NetworkModule() {
    }

    @Provides
    @Singleton
    public static OkHttpClient provideOkHttpClient() {
        return HttpClientProvider.create();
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
