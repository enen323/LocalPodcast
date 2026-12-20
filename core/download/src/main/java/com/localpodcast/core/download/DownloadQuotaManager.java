package com.localpodcast.core.download;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.repository.DownloadRepository;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 存储配额与淘汰管理。
 *
 * <p>新下载将超出配额时，按最近最少使用（{@code lastAccessedAt} / {@code lastPlayedAt} 最旧优先）
 * 淘汰已完成的下载，直到满足配额要求。正在播放、下载中与排队中的任务不会被淘汰；
 * 可淘汰项全部用尽仍不足时，本次下载失败并给出配额不足的提示。
 */
public final class DownloadQuotaManager {

    private final DownloadRepository repository;
    private final DownloadFileStore fileStore;
    private final DownloadGuard guard;
    private final Clock clock;

    public DownloadQuotaManager(DownloadRepository repository, DownloadFileStore fileStore,
                                DownloadGuard guard, Clock clock) {
        this.repository = repository;
        this.fileStore = fileStore;
        this.guard = guard;
        this.clock = clock;
    }

    /**
     * 确保下载新的文件不会超出配额：必要时淘汰已完成的下载。
     *
     * @param additionalBytes 本次下载预计占用的字节数
     * @param quotaBytes      配额上限
     * @return 可以继续下载时返回 true
     */
    public boolean ensureQuota(long additionalBytes, long quotaBytes) {
        if (quotaBytes <= 0L) {
            return true;
        }
        long used = repository.getUsedBytes();
        long required = used + Math.max(0L, additionalBytes);
        if (required <= quotaBytes) {
            return true;
        }
        long need = required - quotaBytes;
        List<DownloadTaskItem> candidates = repository.findEvictionCandidates(protectedIds());
        for (DownloadTaskItem candidate : candidates) {
            if (need <= 0L) {
                break;
            }
            long freed = removeDownload(candidate);
            need -= freed;
        }
        return need <= 0L;
    }

    /**
     * 配额调低后立即淘汰，直到占用空间回到配额以内。
     *
     * @param quotaBytes 新的配额上限
     * @return 被淘汰的剧集数量
     */
    public int evictToFit(long quotaBytes) {
        if (quotaBytes <= 0L) {
            return 0;
        }
        long used = repository.getUsedBytes();
        if (used <= quotaBytes) {
            return 0;
        }
        long need = used - quotaBytes;
        int evicted = 0;
        for (DownloadTaskItem candidate : repository.findEvictionCandidates(protectedIds())) {
            if (need <= 0L) {
                break;
            }
            need -= removeDownload(candidate);
            evicted++;
        }
        return evicted;
    }

    /**
     * 删除一个已完成的下载：删除本地文件并清除下载记录。
     *
     * @return 释放的字节数
     */
    public long removeDownload(DownloadTaskItem item) {
        if (item == null) {
            return 0L;
        }
        long freed = 0L;
        String path = item.getLocalPath();
        if (path != null && !path.trim().isEmpty()) {
            freed += deleteFile(path);
            freed += deleteFile(path + DownloadFileStore.PART_SUFFIX);
        }
        File finalFile = fileStore.findFinalFile(item.getEpisodeId());
        if (finalFile != null) {
            freed += deleteFile(finalFile.getAbsolutePath());
        }
        File partFile = fileStore.findPartFile(item.getEpisodeId());
        if (partFile != null) {
            freed += deleteFile(partFile.getAbsolutePath());
        }
        repository.removeTask(item.getEpisodeId());
        return freed;
    }

    /** 受保护的剧集：正在播放的剧集不参与淘汰。 */
    private List<Long> protectedIds() {
        List<Long> ids = new ArrayList<>();
        if (guard != null) {
            for (DownloadTaskItem task : repository.findEvictionCandidates(Collections.emptyList())) {
                if (guard.isCurrentlyPlaying(task.getEpisodeId())) {
                    ids.add(task.getEpisodeId());
                }
            }
        }
        return ids;
    }

    /** 删除文件并返回释放的字节数。 */
    private long deleteFile(String path) {
        try {
            File file = new File(path);
            if (!file.exists()) {
                return 0L;
            }
            long size = file.length();
            return file.delete() ? size : 0L;
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    /** 当前时间戳。 */
    long now() {
        return clock.nowMillis();
    }
}
