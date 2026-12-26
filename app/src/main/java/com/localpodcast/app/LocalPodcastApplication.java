package com.localpodcast.app;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorkerFactory;
import androidx.work.Configuration;
import androidx.work.WorkManager;

import com.localpodcast.core.download.AutoDownloadService;
import com.localpodcast.core.download.CleanupScheduler;
import com.localpodcast.core.download.DownloadReconciler;
import com.localpodcast.core.download.FeedRefreshScheduler;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.SettingsRepository;

import dagger.hilt.android.HiltAndroidApp;

import javax.inject.Inject;

/**
 * 应用入口。
 *
 * <p>负责 Hilt 组件图的初始化，把 {@link HiltWorkerFactory} 交给 WorkManager，
 * 并在启动时恢复后台定时刷新任务、执行下载对账（数据库与文件系统对账、孤儿清理）
 * 以及注册自动下载的刷新回调。
 */
@HiltAndroidApp
public class LocalPodcastApplication extends Application implements Configuration.Provider {

    @Inject
    HiltWorkerFactory workerFactory;

    @Inject
    FeedRefreshScheduler feedRefreshScheduler;

    @Inject
    SettingsRepository settingsRepository;

    @Inject
    DownloadReconciler downloadReconciler;

    @Inject
    CleanupScheduler cleanupScheduler;

    @Inject
    AutoDownloadService autoDownloadService;

    @Inject
    FeedRepository feedRepository;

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
        initializeWorkManager();
        restorePeriodicRefresh();
        registerAutoDownload();
        scheduleMaintenance();
    }

    /**
     * 用应用的 Hilt WorkerFactory 初始化后台任务框架。
     *
     * <p>清单中已移除框架自带的默认初始化器：默认初始化器会在 ContentProvider 阶段
     * 用默认配置初始化框架，应用提供的 {@link Configuration.Provider} 不会被读取，
     * {@code @HiltWorker}（下载、刷新、维护任务）因此无法被创建，
     * 入队的下载任务会一直停在排队状态。
     *
     * <p>此处位于依赖注入之后，WorkerFactory 已经注入完成。
     */
    private void initializeWorkManager() {
        try {
            if (!WorkManager.isInitialized()) {
                WorkManager.initialize(this, getWorkManagerConfiguration());
            }
        } catch (RuntimeException e) {
            // 初始化失败时不阻断应用启动：后续访问会按应用提供的配置重新初始化。
        }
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

    /**
     * 注册自动下载的刷新回调：手动刷新与后台刷新完成后都会评估新增剧集。
     */
    private void registerAutoDownload() {
        try {
            feedRepository.addRefreshListener(autoDownloadService);
        } catch (RuntimeException ignored) {
            // 注册失败不影响其它启动逻辑
        }
    }

    /**
     * 调度每日维护任务，并在后台执行一次下载对账：
     * 修正"已完成但文件缺失"的记录、复位被杀进程残留的"下载中"任务、清理孤儿文件。
     */
    private void scheduleMaintenance() {
        try {
            cleanupScheduler.applySchedule();
        } catch (RuntimeException ignored) {
            // 调度失败不影响应用启动
        }
        Thread worker = new Thread(() -> {
            try {
                downloadReconciler.reconcile();
            } catch (RuntimeException ignored) {
                // 对账失败不影响应用启动
            }
        }, "download-reconcile");
        worker.setDaemon(true);
        worker.start();
    }
}
