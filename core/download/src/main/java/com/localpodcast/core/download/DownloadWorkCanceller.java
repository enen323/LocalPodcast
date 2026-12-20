package com.localpodcast.core.download;

import androidx.work.WorkManager;

import java.util.List;

/**
 * 下载任务取消器：按剧集取消 WorkManager 中的唯一下载任务。
 *
 * <p>取消订阅时调用，保证该订阅下的下载任务不再继续写入文件。
 */
public final class DownloadWorkCanceller {

    /** 剧集下载任务的唯一任务名前缀。 */
    public static final String UNIQUE_WORK_PREFIX = "episode-download-";

    private final WorkManager workManager;

    public DownloadWorkCanceller(WorkManager workManager) {
        this.workManager = workManager;
    }

    /**
     * 取消指定剧集的全部下载任务。
     */
    public void cancelEpisodeDownloads(List<Long> episodeIds) {
        if (episodeIds == null) {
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
}
