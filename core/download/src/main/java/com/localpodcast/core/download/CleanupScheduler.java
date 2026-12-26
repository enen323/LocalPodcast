package com.localpodcast.core.download;

import android.content.Context;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 每日维护任务调度器：对账、自动清理与自动下载评估的周期性触发。
 */
public final class CleanupScheduler {

    /** 唯一周期任务名。 */
    public static final String UNIQUE_WORK_NAME = "local-podcast-maintenance";

    /** 执行间隔（小时）。 */
    public static final long INTERVAL_HOURS = 24L;

    private final Supplier<WorkManager> workManagerSupplier;

    public CleanupScheduler(WorkManager workManager) {
        this(() -> workManager);
    }

    public CleanupScheduler(Context context) {
        this(lazyWorkManager(context));
    }

    public CleanupScheduler(Supplier<WorkManager> workManagerSupplier) {
        this.workManagerSupplier = workManagerSupplier == null ? () -> null : workManagerSupplier;
    }

    /** 调度每日维护任务。 */
    public void applySchedule() {
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        workManager.enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
                buildPeriodicRequest());
    }

    /** 取消每日维护任务。 */
    public void cancel() {
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME);
    }

    /**
     * 构造周期任务请求：不声明框架的网络约束。
     *
     * <p>框架的网络约束要求网络已被系统验证，在未验证的网络上永远不满足，
     * 维护任务会一直不执行；对账与清理本身不依赖网络。
     */
    public PeriodicWorkRequest buildPeriodicRequest() {
        return new PeriodicWorkRequest.Builder(CleanupWorker.class, INTERVAL_HOURS, TimeUnit.HOURS)
                .build();
    }

    /** 基于应用上下文构造延迟获取的 WorkManager。 */
    private static Supplier<WorkManager> lazyWorkManager(Context context) {
        Context appContext = context == null ? null : context.getApplicationContext();
        return () -> appContext == null ? null : WorkManager.getInstance(appContext);
    }

    /** 延迟获取 WorkManager。 */
    private WorkManager resolveWorkManager() {
        try {
            return workManagerSupplier.get();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
