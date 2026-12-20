package com.localpodcast.core.download.di;

import android.content.Context;

import androidx.work.WorkManager;

import com.localpodcast.core.download.DownloadWorkCanceller;
import com.localpodcast.core.download.FeedRefreshScheduler;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 提供后台刷新调度器与下载任务取消器。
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

    /** 下载任务取消器：取消订阅时终止该订阅的下载任务。 */
    @Provides
    @Singleton
    public static DownloadWorkCanceller provideDownloadWorkCanceller(@ApplicationContext Context context) {
        return new DownloadWorkCanceller(WorkManager.getInstance(context));
    }
}
