package com.localpodcast.app;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorkerFactory;
import androidx.work.Configuration;

import com.localpodcast.core.download.FeedRefreshScheduler;
import com.localpodcast.core.model.repository.SettingsRepository;

import dagger.hilt.android.HiltAndroidApp;

import javax.inject.Inject;

/**
 * 应用入口。
 *
 * <p>负责 Hilt 组件图的初始化，把 {@link HiltWorkerFactory} 交给 WorkManager，
 * 并在启动时按设置中的间隔恢复后台定时刷新任务。
 */
@HiltAndroidApp
public class LocalPodcastApplication extends Application implements Configuration.Provider {

    @Inject
    HiltWorkerFactory workerFactory;

    @Inject
    FeedRefreshScheduler feedRefreshScheduler;

    @Inject
    SettingsRepository settingsRepository;

    @NonNull
    @Override
    public Configuration getWorkManagerConfiguration() {
        return new Configuration.Builder()
                .setWorkerFactory(workerFactory)
                .setMinimumLoggingLevel(android.util.Log.INFO)
                .build();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        restorePeriodicRefresh();
    }

    /**
     * 恢复后台定时刷新任务：读取设置中的间隔并重新调度（WorkManager 中的任务持久化，
     * 关闭时保持关闭）。
     */
    private void restorePeriodicRefresh() {
        Thread worker = new Thread(() -> {
            try {
                feedRefreshScheduler.applySchedule(settingsRepository.getRefreshInterval());
            } catch (RuntimeException ignored) {
                // 启动阶段读取设置失败时不阻塞应用启动
            }
        }, "feed-schedule-restore");
        worker.setDaemon(true);
        worker.start();
    }
}
