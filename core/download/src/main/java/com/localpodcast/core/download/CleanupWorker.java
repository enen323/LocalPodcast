package com.localpodcast.core.download;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorker;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

/**
 * 每日维护任务：执行对账、自动清理与自动下载评估。
 */
@HiltWorker
public class CleanupWorker extends Worker {

    private final DownloadReconciler reconciler;
    private final AutoCleanupService autoCleanupService;
    private final AutoDownloadService autoDownloadService;

    @AssistedInject
    public CleanupWorker(@Assisted @NonNull Context appContext,
                         @Assisted @NonNull WorkerParameters workerParams,
                         DownloadReconciler reconciler,
                         AutoCleanupService autoCleanupService,
                         AutoDownloadService autoDownloadService) {
        super(appContext, workerParams);
        this.reconciler = reconciler;
        this.autoCleanupService = autoCleanupService;
        this.autoDownloadService = autoDownloadService;
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            reconciler.reconcile();
        } catch (RuntimeException ignored) {
            // 对账失败不影响后续清理
        }
        try {
            autoCleanupService.evaluate();
        } catch (RuntimeException ignored) {
            // 清理失败不影响后续评估
        }
        try {
            autoDownloadService.evaluateAllFeeds();
        } catch (RuntimeException ignored) {
            // 自动下载失败不影响任务结果
        }
        return Result.success();
    }
}
