package com.localpodcast.core.download;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.repository.DownloadRepository;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 下载状态与文件系统的对账器。
 *
 * <p>启动时执行，处理三类不一致：
 * <ul>
 *   <li>数据库标记为下载中但进程已被杀死：复位为排队中，等待重新调度；</li>
 *   <li>数据库标记为已完成但本地文件缺失：修正为失败并给出可读原因；</li>
 *   <li>文件系统中没有数据库记录的孤儿文件：直接清理。</li>
 * </ul>
 *
 * <p>排队中的任务会被重新调度：刷新后台任务的请求，旧版本留下的、永远无法满足的
 * 网络约束因此不会把任务永久卡在排队状态。
 *
 * <p>同时把分片文件的实际大小同步到数据库，保证续传偏移与文件真实长度一致。
 */
public final class DownloadReconciler {

    /** 对账结果。 */
    public static final class Report {

        private int resetDownloading;
        private int missingFiles;
        private int orphanFilesDeleted;
        private int bytesSynced;
        private int rescheduled;

        /** 被复位为排队中的任务数。 */
        public int getResetDownloading() {
            return resetDownloading;
        }

        /** 记录为完成但文件缺失的任务数。 */
        public int getMissingFiles() {
            return missingFiles;
        }

        /** 清理的孤儿文件数。 */
        public int getOrphanFilesDeleted() {
            return orphanFilesDeleted;
        }

        /** 字节数被同步的任务数。 */
        public int getBytesSynced() {
            return bytesSynced;
        }

        /** 重新调度的排队任务数。 */
        public int getRescheduled() {
            return rescheduled;
        }
    }

    private final DownloadRepository repository;
    private final DownloadFileStore fileStore;
    private final Clock clock;
    private final DownloadScheduler scheduler;

    public DownloadReconciler(DownloadRepository repository, DownloadFileStore fileStore, Clock clock,
                              DownloadScheduler scheduler) {
        this.repository = repository;
        this.fileStore = fileStore;
        this.clock = clock;
        this.scheduler = scheduler;
    }

    /**
     * 执行对账。
     */
    public Report reconcile() {
        Report report = new Report();
        long now = clock.nowMillis();

        // 进程刚启动，不可能有正在运行的下载：把"下载中"复位为排队中。
        report.resetDownloading = repository.resetStaleDownloading(now);

        List<DownloadTaskItem> tasks = repository.findAllTasks();
        Set<Long> known = new HashSet<>();
        for (DownloadTaskItem task : tasks) {
            long episodeId = task.getEpisodeId();
            known.add(episodeId);
            if (task.getState() == DownloadState.COMPLETED) {
                File finalFile = fileStore.findFinalFile(episodeId);
                if (finalFile == null || !finalFile.exists()) {
                    repository.markFailed(episodeId, "本地文件缺失，请重新下载", now);
                    report.missingFiles++;
                } else {
                    // 已完成的任务不应残留分片文件
                    File partFile = fileStore.findPartFile(episodeId);
                    if (partFile != null && partFile.exists() && partFile.delete()) {
                        report.orphanFilesDeleted++;
                    }
                }
                continue;
            }
            // 进行中的任务：分片文件的实际大小即续传偏移。
            File partFile = fileStore.findPartFile(episodeId);
            long actual = partFile == null || !partFile.exists() ? 0L : partFile.length();
            if (actual != task.getBytesDownloaded()) {
                repository.updateProgress(episodeId, actual, task.getTotalBytes(),
                        partFile == null ? task.getLocalPath() : partFile.getAbsolutePath(),
                        task.getEtag(), task.getLastModified(), now);
                report.bytesSynced++;
            }
        }

        // 重新调度排队中的任务：刷新后台任务的请求（旧版本留下的网络约束永远无法满足），
        // 没有对应后台任务的排队记录也会重新获得调度。
        report.rescheduled = rescheduleQueuedTasks();

        // 孤儿文件：文件系统中有、数据库中无对应记录。
        for (File file : fileStore.listFiles()) {
            long episodeId = DownloadFileStore.episodeIdOf(file);
            if (episodeId < 0L || !known.contains(episodeId)) {
                if (file.delete()) {
                    report.orphanFilesDeleted++;
                }
            }
        }
        return report;
    }

    /**
     * 重新调度排队中的下载任务。
     *
     * @return 重新调度的任务数量
     */
    private int rescheduleQueuedTasks() {
        if (scheduler == null) {
            return 0;
        }
        List<Long> queued = repository.findQueuedEpisodeIds();
        for (Long episodeId : queued) {
            if (episodeId == null) {
                continue;
            }
            try {
                scheduler.enqueue(episodeId);
            } catch (RuntimeException ignored) {
                // 调度失败不影响其它任务的重新调度
            }
        }
        return queued.size();
    }
}
