package com.localpodcast.core.download;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.localpodcast.core.model.RefreshInterval;

import java.util.concurrent.TimeUnit;

/**
 * 后台定时刷新调度器。
 *
 * <p>使用唯一周期任务（unique periodic work），网络已连接才执行；设置变更时重新调度，
 * 关闭时取消任务。任务持久化在 WorkManager 中，重启 App 后仍然生效。
 */
public final class FeedRefreshScheduler {

    /** 唯一周期任务名称。 */
    public static final String UNIQUE_WORK_NAME = "local-podcast-feed-refresh";

    private final WorkManager workManager;

    public FeedRefreshScheduler(WorkManager workManager) {
        this.workManager = workManager;
    }

    public FeedRefreshScheduler(Context context) {
        this(WorkManager.getInstance(context));
    }

    /**
     * 应用刷新间隔：关闭时取消任务，否则按间隔重新调度。
     */
    public void applySchedule(RefreshInterval interval) {
        if (interval == null || !interval.isEnabled()) {
            cancel();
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
}
