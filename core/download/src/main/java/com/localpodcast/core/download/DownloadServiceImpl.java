package com.localpodcast.core.download;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.io.File;
import java.util.List;

/**
 * 下载服务实现：界面层的下载操作入口。
 *
 * <p>所有状态变化先落库再调度后台任务，数据库是唯一事实来源；
 * 重复点击下载不会产生重复任务（唯一任务名 + 库内状态判断）。
 */
public final class DownloadServiceImpl implements DownloadService {

    private final DownloadRepository repository;
    private final DownloadScheduler scheduler;
    private final DownloadFileStore fileStore;
    private final DownloadQuotaManager quotaManager;
    private final DownloadSettingsRepository settingsRepository;
    private final EpisodeRepository episodeRepository;
    private final DownloadGuard guard;
    private final Clock clock;

    public DownloadServiceImpl(DownloadRepository repository, DownloadScheduler scheduler,
                               DownloadFileStore fileStore, DownloadQuotaManager quotaManager,
                               DownloadSettingsRepository settingsRepository,
                               EpisodeRepository episodeRepository, DownloadGuard guard, Clock clock) {
        this.repository = repository;
        this.scheduler = scheduler;
        this.fileStore = fileStore;
        this.quotaManager = quotaManager;
        this.settingsRepository = settingsRepository;
        this.episodeRepository = episodeRepository;
        this.guard = guard;
        this.clock = clock;
    }

    @Override
    public void enqueue(long episodeId) {
        if (episodeId <= 0L) {
            return;
        }
        DownloadTaskItem existing = repository.findTask(episodeId);
        if (existing != null && existing.getState() == DownloadState.COMPLETED) {
            // 已完成的剧集不重复入队。
            return;
        }
        repository.markQueued(episodeId, clock.nowMillis());
        scheduler.enqueue(episodeId);
    }

    @Override
    public void enqueueAll(long feedId) {
        List<Long> episodeIds = repository.findEpisodeIdsToDownload(feedId);
        for (Long episodeId : episodeIds) {
            if (episodeId != null) {
                enqueue(episodeId);
            }
        }
    }

    @Override
    public void pause(long episodeId) {
        repository.markPaused(episodeId, clock.nowMillis());
        scheduler.cancel(episodeId);
    }

    @Override
    public void resume(long episodeId) {
        repository.markQueued(episodeId, clock.nowMillis());
        scheduler.enqueue(episodeId);
    }

    @Override
    public void cancel(long episodeId) {
        scheduler.cancel(episodeId);
        deleteFiles(episodeId);
        repository.removeTask(episodeId);
    }

    @Override
    public void deleteDownload(long episodeId) {
        scheduler.cancel(episodeId);
        deleteFiles(episodeId);
        repository.removeTask(episodeId);
        if (guard != null && guard.isCurrentlyPlaying(episodeId)) {
            // 正在播放的剧集被删除：安全停止并切回在线流。
            guard.onLocalFileRemoved(episodeId);
        }
    }

    @Override
    public void retry(long episodeId) {
        repository.resetAttempt(episodeId, clock.nowMillis());
        repository.markQueued(episodeId, clock.nowMillis());
        scheduler.enqueueReplacing(episodeId);
    }

    @Override
    public void setQuotaBytes(long quotaBytes) {
        settingsRepository.setDownloadQuotaBytes(quotaBytes);
        quotaManager.evictToFit(settingsRepository.getDownloadQuotaBytes());
    }

    /** 删除剧集对应的本地文件与分片文件。 */
    private void deleteFiles(long episodeId) {
        DownloadTaskItem task = repository.findTask(episodeId);
        if (task != null && task.getLocalPath() != null && !task.getLocalPath().trim().isEmpty()) {
            deleteQuietly(task.getLocalPath());
            deleteQuietly(task.getLocalPath() + DownloadFileStore.PART_SUFFIX);
        }
        File finalFile = fileStore.findFinalFile(episodeId);
        if (finalFile != null) {
            deleteQuietly(finalFile.getAbsolutePath());
        }
        File partFile = fileStore.findPartFile(episodeId);
        if (partFile != null) {
            deleteQuietly(partFile.getAbsolutePath());
        }
    }

    /** 删除文件；失败时静默忽略（记录会由对账环节清理）。 */
    private static void deleteQuietly(String path) {
        try {
            File file = new File(path);
            if (file.exists()) {
                file.delete();
            }
        } catch (RuntimeException ignored) {
            // 删除失败不影响状态更新
        }
    }

    /** 剧集是否可下载。 */
    public boolean isDownloadable(long episodeId) {
        com.localpodcast.core.model.Episode episode = episodeRepository.findEpisodeById(episodeId);
        return episode != null && episode.isPlayable()
                && episode.mediaKind != com.localpodcast.core.model.MediaKind.VIDEO;
    }
}
