package com.localpodcast.app;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorkerFactory;
import androidx.work.Configuration;

import dagger.hilt.android.HiltAndroidApp;

import javax.inject.Inject;

/**
 * 应用入口。
 *
 * <p>M0 骨架：只负责 Hilt 组件图的初始化，以及把 {@link HiltWorkerFactory} 交给 WorkManager，
 * 使后续里程碑（M5）的下载 / 定时刷新 Worker 能够直接使用依赖注入。
 */
@HiltAndroidApp
public class LocalPodcastApplication extends Application implements Configuration.Provider {

    @Inject
    HiltWorkerFactory workerFactory;

    @NonNull
    @Override
    public Configuration getWorkManagerConfiguration() {
        return new Configuration.Builder()
                .setWorkerFactory(workerFactory)
                .setMinimumLoggingLevel(android.util.Log.INFO)
                .build();
    }
}
