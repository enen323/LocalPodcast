package com.localpodcast.core.download;

import android.content.Context;

import androidx.work.WorkManager;

import java.util.List;
import java.util.function.Supplier;

/**
 * 下载任务取消器：按剧集取消 WorkManager 中的唯一下载任务。
 *
 * <p>取消订阅时调用，保证该订阅下的下载任务不再继续写入文件。
 * WorkManager 采用延迟获取：只有真正需要取消任务时才初始化，
 * 避免依赖注入阶段就强制初始化后台任务框架。
 */
public final class DownloadWorkCanceller {

    /** 剧集下载任务的唯一任务名前缀。 */
    public static final String UNIQUE_WORK_PREFIX = "episode-download-";

    private final Supplier<WorkManager> workManagerSupplier;

    public DownloadWorkCanceller(WorkManager workManager) {
        this(() -> workManager);
    }

    public DownloadWorkCanceller(Context context) {
        this(lazyWorkManager(context));
    }

    public DownloadWorkCanceller(Supplier<WorkManager> workManagerSupplier) {
        this.workManagerSupplier = workManagerSupplier == null ? () -> null : workManagerSupplier;
    }

    /**
     * 取消指定剧集的全部下载任务。
     */
    public void cancelEpisodeDownloads(List<Long> episodeIds) {
        if (episodeIds == null || episodeIds.isEmpty()) {
            return;
        }
        WorkManager workManager = resolveWorkManager();
        if (workManager == null) {
            return;
        }
        for (int i = 0; i < episodeIds.size(); i++) {
            Long episodeId = episodeIds.get(i);
            if (episodeId == null) {
                continue;
            }
            workManager.cancelUniqueWork(uniqueWorkName(episodeId));
        }
    }

    /**
     * 构造剧集下载任务的唯一任务名。
     */
    public static String uniqueWorkName(long episodeId) {
        return UNIQUE_WORK_PREFIX + episodeId;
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
            // WorkManager 尚未初始化时跳过取消，不影响取消订阅的其他清理动作。
            return null;
        }
    }
}
