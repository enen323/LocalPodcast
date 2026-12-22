package com.localpodcast.core.download;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.io.File;

/**
 * 下载任务的执行者：完整跑通一次"排队 → 下载中 → 完成 / 失败 / 暂停"的状态流转。
 *
 * <p>并发与排队顺序由数据库准入控制保证：同时最多 {@link DownloadScheduler#MAX_CONCURRENT_DOWNLOADS}
 * 个任务运行，其余保持排队并等待名额释放。
 */
public final class DownloadTaskRunner {

    /** 自动重试次数上限。 */
    public static final int MAX_ATTEMPTS = 3;

    /** 等待下载名额的最长时间（毫秒）。 */
    public static final long SLOT_WAIT_TIMEOUT_MS = 60_000L;

    /** 等待名额时的轮询间隔（毫秒）。 */
    public static final long SLOT_POLL_INTERVAL_MS = 200L;

    /** 单次执行的结果。 */
    public enum Status {

        /** 下载完成。 */
        COMPLETED,

        /** 下载失败（永久错误或超过重试上限）。 */
        FAILED,

        /** 可重试故障，等待退避后重试。 */
        RETRY,

        /** 用户暂停，保留已下载字节。 */
        PAUSED,

        /** 任务无需执行。 */
        SKIPPED
    }

    /** 执行结果。 */
    public static final class Result {

        private final Status status;
        private final String message;

        Result(Status status, String message) {
            this.status = status;
            this.message = message;
        }

        public Status getStatus() {
            return status;
        }

        public String getMessage() {
            return message;
        }
    }

    private final DownloadRepository repository;
    private final EpisodeRepository episodeRepository;
    private final DownloadFileStore fileStore;
    private final StorageSpaceChecker spaceChecker;
    private final DownloadQuotaManager quotaManager;
    private final EpisodeDownloader downloader;
    private final DownloadSettingsRepository settingsRepository;
    private final DownloadSlotSignal slotSignal;
    private final Clock clock;
    private final AutoCleanupService autoCleanupService;

    public DownloadTaskRunner(DownloadRepository repository, EpisodeRepository episodeRepository,
                              DownloadFileStore fileStore, StorageSpaceChecker spaceChecker,
                              DownloadQuotaManager quotaManager, EpisodeDownloader downloader,
                              DownloadSettingsRepository settingsRepository,
                              DownloadSlotSignal slotSignal, Clock clock,
                              AutoCleanupService autoCleanupService) {
        this.repository = repository;
        this.episodeRepository = episodeRepository;
        this.fileStore = fileStore;
        this.spaceChecker = spaceChecker;
        this.quotaManager = quotaManager;
        this.downloader = downloader;
        this.settingsRepository = settingsRepository;
        this.slotSignal = slotSignal;
        this.clock = clock;
        this.autoCleanupService = autoCleanupService;
    }

    /**
     * 执行一次下载任务。
     */
    public Result run(long episodeId) {
        DownloadTaskItem task = repository.findTask(episodeId);
        if (task == null) {
            return new Result(Status.SKIPPED, "没有下载任务");
        }
        if (task.getState() != DownloadState.QUEUED && task.getState() != DownloadState.DOWNLOADING) {
            return new Result(Status.SKIPPED, "任务当前状态为" + task.getState());
        }
        if (!admit(episodeId)) {
            DownloadState state = repository.findState(episodeId);
            if (state == DownloadState.PAUSED) {
                return new Result(Status.PAUSED, "下载已暂停");
            }
            return new Result(Status.RETRY, "等待下载名额");
        }
        try {
            return execute(episodeId, task);
        } finally {
            slotSignal.signalAll();
        }
    }

    /**
     * 标记为等待网络：任务保持排队状态并记录原因，等网络恢复后由后台任务框架重新执行。
     *
     * <p>不会消耗重试次数：网络不可用不是下载本身的失败。
     */
    public void markWaitingForNetwork(long episodeId, String message) {
        repository.markQueuedWithReason(episodeId, message, clock.nowMillis());
    }

    /**
     * 准入控制：等待并发名额与排队顺序都满足后才开始下载。
     */
    private boolean admit(long episodeId) {
        long deadline = System.currentTimeMillis() + SLOT_WAIT_TIMEOUT_MS;
        while (true) {
            if (repository.tryAdmit(episodeId, DownloadScheduler.MAX_CONCURRENT_DOWNLOADS,
                    clock.nowMillis())) {
                return true;
            }
            DownloadState state = repository.findState(episodeId);
            if (state != DownloadState.QUEUED && state != DownloadState.DOWNLOADING) {
                return false;
            }
            if (System.currentTimeMillis() >= deadline) {
                return false;
            }
            slotSignal.await(SLOT_POLL_INTERVAL_MS);
        }
    }

    /** 真正执行下载。 */
    private Result execute(long episodeId, DownloadTaskItem task) {
        long now = clock.nowMillis();
        Episode episode = episodeRepository.findEpisodeById(episodeId);
        if (episode == null) {
            repository.markFailed(episodeId, "剧集不存在", now);
            return new Result(Status.FAILED, "剧集不存在");
        }
        if (episode.mediaKind == MediaKind.VIDEO) {
            repository.markFailed(episodeId, "本期不支持下载视频", now);
            return new Result(Status.FAILED, "本期不支持下载视频");
        }
        if (!episode.isPlayable()) {
            repository.markFailed(episodeId, "剧集没有可下载的媒体地址", now);
            return new Result(Status.FAILED, "剧集没有可下载的媒体地址");
        }

        File finalFile = fileStore.finalFile(episodeId, episode.mimeType, episode.enclosureUrl);
        File partFile = fileStore.partFile(finalFile);
        long expected = episode.sizeBytes == null ? 0L : episode.sizeBytes;

        if (!hasEnoughSpace(finalFile, expected)) {
            repository.markFailed(episodeId, "设备存储空间不足，请清理后重试", now);
            return new Result(Status.FAILED, "设备存储空间不足");
        }
        long quota = settingsRepository.getDownloadQuotaBytes();
        if (!quotaManager.ensureQuota(expected, quota)) {
            repository.markFailed(episodeId, "存储配额不足，请调整配额或删除已下载内容", now);
            return new Result(Status.FAILED, "存储配额不足");
        }

        long existing = partFile.exists() ? partFile.length() : 0L;
        repository.updateProgress(episodeId, existing, expected, finalFile.getAbsolutePath(),
                task.getEtag(), task.getLastModified(), now);

        final long currentEpisodeId = episodeId;
        DownloadOutcome outcome = downloader.download(episode.enclosureUrl, partFile, finalFile,
                task.getEtag(), task.getLastModified(), expected,
                (bytes, total, etag, lastModified) -> repository.updateProgress(currentEpisodeId,
                        bytes, total, finalFile.getAbsolutePath(), etag, lastModified, clock.nowMillis()),
                () -> {
                    DownloadState state = repository.findState(currentEpisodeId);
                    return state != DownloadState.DOWNLOADING;
                });

        return handleOutcome(episodeId, outcome);
    }

    /** 处理下载结果。 */
    private Result handleOutcome(long episodeId, DownloadOutcome outcome) {
        long now = clock.nowMillis();
        switch (outcome.getType()) {
            case COMPLETED:
                repository.markCompleted(episodeId, outcome.getLocalPath(),
                        outcome.getBytesDownloaded(), outcome.getEtag(), outcome.getLastModified(), now);
                repository.touchAccessed(episodeId, now);
                if (autoCleanupService != null) {
                    try {
                        autoCleanupService.evaluate();
                    } catch (RuntimeException ignored) {
                        // 清理失败不影响本次下载结果
                    }
                }
                return new Result(Status.COMPLETED, "下载完成");
            case RETRYABLE_ERROR:
                int attempts = repository.incrementAttempt(episodeId, now);
                if (attempts > MAX_ATTEMPTS) {
                    String reason = "下载失败：" + outcome.getMessage();
                    repository.markFailed(episodeId, reason, now);
                    return new Result(Status.FAILED, reason);
                }
                repository.moveToQueueTail(episodeId, now);
                repository.markQueued(episodeId, now);
                return new Result(Status.RETRY, outcome.getMessage());
            case PERMANENT_ERROR:
                repository.markFailed(episodeId, outcome.getMessage(), now);
                return new Result(Status.FAILED, outcome.getMessage());
            case CANCELLED:
            default:
                DownloadState state = repository.findState(episodeId);
                if (state == DownloadState.PAUSED) {
                    return new Result(Status.PAUSED, "下载已暂停");
                }
                return new Result(Status.SKIPPED, "下载已取消");
        }
    }

    /**
     * 设备空间检查：要求剩余空间不小于媒体大小的 1.1 倍，且至少预留 50MB。
     */
    boolean hasEnoughSpace(File target, long mediaBytes) {
        long required = (long) Math.ceil(Math.max(0L, mediaBytes) * 1.1d);
        long reserve = 50L * 1024L * 1024L;
        required = Math.max(required, reserve);
        if (required <= 0L) {
            return true;
        }
        return spaceChecker.availableBytes() >= required;
    }
}
