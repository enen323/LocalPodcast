package com.localpodcast.core.download;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 下载任务调度器：把下载请求交给 WorkManager。
 *
 * <p>每个剧集对应一个唯一任务名（{@code episode-download-<剧集 id>}），
 * 重复点击下载不会产生重复任务；任务持久化在 WorkManager 中，进程重启后继续执行。
 *
 * <p>下载任务不声明后台任务框架的网络约束：框架的网络约束要求网络已被系统验证，
 * 在"已连接但未验证"的网络上（受限网络、部分连通、模拟器上的移动网络等）永远不满足，
 * 任务会一直停在排队状态且界面看不出原因。网络要求改为在任务执行前由
 * {@link NetworkAvailability} 判断，不满足时任务保持排队并记录原因，等待重试。
 */
public final class DownloadScheduler {

    /** 同时最多运行中的下载任务数。 */
    public static final int MAX_CONCURRENT_DOWNLOADS = 2;

    /** 退避基数（WorkManager 最小退避为 10 秒）。 */
    public static final long BACKOFF_SECONDS = 10L;

    private final Supplier<WorkManager> workManagerSupplier;

    public DownloadScheduler(WorkManager workManager) {
        this(() -> workManager);
    }

    public DownloadScheduler(Context context) {
        this(lazyWorkManager(context));
    }

    public DownloadScheduler(Supplier<WorkManager> workManagerSupplier) {
        this.workManagerSupplier = workManagerSupplier == null ? () -> null : workManagerSupplier;
    }

    /**
     * 入队下载任务（任意可用网络）。
     *
     * <p>已存在同名单任务时更新它的请求而不是新建：既不会重复下载，
     * 也能把旧版本留下的、永远无法满足的网络约束刷新掉。
     */
    public void enqueue(long episodeId) {
        enqueue(episodeId, DownloadNetworkPolicy.ANY, ExistingWorkPolicy.REPLACE);
    }

    /**
     * 入队下载任务（仅在不计费网络下执行，用于自动下载的"仅 Wi-Fi"设置）。
     */
    public void enqueueWifiOnly(long episodeId) {
        enqueue(episodeId, DownloadNetworkPolicy.UNMETERED, ExistingWorkPolicy.REPLACE);
    }

    /**
     * 重新入队：替换已有任务，用于手动重试（重置退避）。
     */
    public void enqueueReplacing(long episodeId) {
        enqueue(episodeId, DownloadNetworkPolicy.ANY, ExistingWorkPolicy.REPLACE);
    }

    /**
     * 入队下载任务。
     *
     * @param episodeId    剧集 id
     * @param networkPolicy 网络要求
     * @param policy       已有同名任务时的处理策略
     */
    public void enqueue(long episodeId, DownloadNetworkPolicy networkPolicy,
                        ExistingWorkPolicy policy) {
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        workManager.enqueueUniqueWork(DownloadWorkCanceller.uniqueWorkName(episodeId), policy,
                buildRequest(episodeId, networkPolicy));
    }

    /** 取消指定剧集的下载任务。 */
    public void cancel(long episodeId) {
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        workManager.cancelUniqueWork(DownloadWorkCanceller.uniqueWorkName(episodeId));
    }

    /**
     * 构造一次性下载任务请求。
     *
     * <p>请求本身不声明网络约束；网络要求写在输入数据里，由 Worker 执行前判断。
     */
    public OneTimeWorkRequest buildRequest(long episodeId, DownloadNetworkPolicy networkPolicy) {
        DownloadNetworkPolicy effective =
                networkPolicy == null ? DownloadNetworkPolicy.ANY : networkPolicy;
        Data input = new Data.Builder()
                .putLong(DownloadWorker.KEY_EPISODE_ID, episodeId)
                .putBoolean(DownloadWorker.KEY_REQUIRE_UNMETERED,
                        effective == DownloadNetworkPolicy.UNMETERED)
                .build();
        return new OneTimeWorkRequest.Builder(DownloadWorker.class)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .setInputData(input)
                .addTag(TAG)
                .build();
    }

    /** 下载任务的通用标签。 */
    public static final String TAG = "episode-download";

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
            // WorkManager 尚未初始化时跳过调度，不影响其它逻辑
            return null;
        }
    }
}
