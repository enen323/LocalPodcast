package com.localpodcast.core.download.di;

import android.content.Context;

import com.localpodcast.core.download.FeedRefreshScheduler;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 提供后台刷新调度器。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class DownloadModule {

    private DownloadModule() {
    }

    @Provides
    @Singleton
    public static FeedRefreshScheduler provideFeedRefreshScheduler(@ApplicationContext Context context) {
        return new FeedRefreshScheduler(context);
    }
}
