package com.localpodcast.core.download;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.localpodcast.core.model.RefreshInterval;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 后台定时刷新调度器。
 *
 * <p>使用唯一周期任务（unique periodic work），网络已连接才执行；设置变更时重新调度，
 * 关闭时取消任务。任务持久化在 WorkManager 中，重启 App 后仍然生效。
 * WorkManager 采用延迟获取，避免依赖注入阶段就强制初始化后台任务框架。
 */
public final class FeedRefreshScheduler {

    /** 唯一周期任务名称。 */
    public static final String UNIQUE_WORK_NAME = "local-podcast-feed-refresh";

    private final Supplier<WorkManager> workManagerSupplier;

    public FeedRefreshScheduler(WorkManager workManager) {
        this(() -> workManager);
    }

    public FeedRefreshScheduler(Context context) {
        this(lazyWorkManager(context));
    }

    public FeedRefreshScheduler(Supplier<WorkManager> workManagerSupplier) {
        this.workManagerSupplier = workManagerSupplier == null ? () -> null : workManagerSupplier;
    }

    /**
     * 应用刷新间隔：关闭时取消任务，否则按间隔重新调度。
     */
    public void applySchedule(RefreshInterval interval) {
        if (interval == null || !interval.isEnabled()) {
            cancel();
            return;
        }
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        workManager.enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
                buildPeriodicRequest(interval));
    }

    /**
     * 设置变更后重新调度。
     */
    public void reschedule(RefreshInterval interval) {
        applySchedule(interval);
    }

    /**
     * 取消定时刷新。
     */
    public void cancel() {
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME);
    }

    /**
     * 构造周期任务请求：网络已连接约束 + 指定间隔。
     */
    public PeriodicWorkRequest buildPeriodicRequest(RefreshInterval interval) {
        RefreshInterval target = interval == null ? RefreshInterval.DEFAULT : interval;
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        return new PeriodicWorkRequest.Builder(FeedUpdateWorker.class,
                target.getHours(), TimeUnit.HOURS)
                .setConstraints(constraints)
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
            // WorkManager 尚未初始化时跳过调度，不影响应用启动。
            return null;
        }
    }
}
