package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.DownloadTaskDao;
import com.localpodcast.core.database.dao.EpisodeDao;
import com.localpodcast.core.database.entity.DownloadCandidateRow;
import com.localpodcast.core.database.entity.DownloadCleanupRow;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.DownloadTaskRow;
import com.localpodcast.core.model.DownloadCandidate;
import com.localpodcast.core.model.DownloadCleanupCandidate;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.repository.DownloadRepository;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * 下载任务仓库实现：读取走 Room LiveData，写入进入单线程写队列串行执行。
 *
 * <p>状态机与并发准入都在数据库层完成，数据库是唯一事实来源：
 * 进程重启后仍能依据库中状态判断哪些任务可以继续、哪些需要复位。
 *
 * <p>已用空间按本地文件实际大小汇总（完成态统计最终文件，进行中统计分片文件），
 * 统计在后台线程完成，避免阻塞主线程。
 */
public final class DownloadRepositoryImpl implements DownloadRepository {

    /** 分片文件后缀。 */
    public static final String PART_SUFFIX = ".part";

    /** 无保护项时使用的占位 id，避免生成空集合的 SQL 条件。 */
    private static final long NO_PROTECTION_PLACEHOLDER = -1L;

    private final AppDatabase database;
    private final DownloadTaskDao taskDao;
    private final EpisodeDao episodeDao;
    private final WriteQueue writeQueue;
    private final Clock clock;

    private final ExecutorService statsExecutor;
    private final LiveData<List<DownloadTaskItem>> taskItems;
    private final LiveData<Long> usedBytes;

    public DownloadRepositoryImpl(AppDatabase database, WriteQueue writeQueue, Clock clock) {
        this.database = database;
        this.taskDao = database.downloadTaskDao();
        this.episodeDao = database.episodeDao();
        this.writeQueue = writeQueue;
        this.clock = clock;
        this.statsExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "podcast-download-stats");
                thread.setDaemon(true);
                return thread;
            }
        });
        this.taskItems = mapTasks(taskDao.observeRows());
        this.usedBytes = mapUsedBytes(taskDao.observeRows());
    }

    // ------------------------------------------------------------ 观察

    @Override
    public LiveData<List<DownloadTaskItem>> observeTasks() {
        return taskItems;
    }

    @Override
    public LiveData<Long> observeUsedBytes() {
        return usedBytes;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public DownloadTaskItem findTask(long episodeId) {
        DownloadTaskRow row = taskDao.findRow(episodeId);
        return row == null ? null : toItem(row);
    }

    @Override
    public DownloadState findState(long episodeId) {
        DownloadTaskEntity task = taskDao.findByEpisode(episodeId);
        return task == null ? null : task.state;
    }

    @Override
    public long getUsedBytes() {
        return computeUsedBytes(taskDao.getRows());
    }

    @Override
    public List<Long> findQueuedEpisodeIds() {
        List<Long> ids = taskDao.getQueuedEpisodeIds();
        return ids == null ? Collections.emptyList() : ids;
    }

    @Override
    public Long findOldestQueuedEpisodeId() {
        return taskDao.getOldestQueuedEpisodeId();
    }

    @Override
    public List<DownloadTaskItem> findEvictionCandidates(List<Long> protectedEpisodeIds) {
        List<Long> safe = protectedEpisodeIds == null || protectedEpisodeIds.isEmpty()
                ? Collections.singletonList(NO_PROTECTION_PLACEHOLDER) : protectedEpisodeIds;
        List<DownloadTaskRow> rows = taskDao.getEvictionCandidates(safe);
        List<DownloadTaskItem> result = new ArrayList<>();
        if (rows != null) {
            for (DownloadTaskRow row : rows) {
                result.add(toItem(row));
            }
        }
        return result;
    }

    @Override
    public List<Long> findEpisodeIdsToDownload(long feedId) {
        List<Long> ids = episodeDao.getDownloadableEpisodeIds(feedId);
        return ids == null ? Collections.emptyList() : ids;
    }

    @Override
    public List<DownloadCandidate> findAutoDownloadCandidates(long feedId, long sinceTimestamp) {
        List<DownloadCandidateRow> rows = episodeDao.getAutoDownloadCandidates(feedId, sinceTimestamp);
        List<DownloadCandidate> result = new ArrayList<>();
        if (rows != null) {
            for (DownloadCandidateRow row : rows) {
                result.add(toCandidate(row));
            }
        }
        return result;
    }

    @Override
    public List<DownloadTaskItem> findAllTasks() {
        List<DownloadTaskRow> rows = taskDao.getRows();
        List<DownloadTaskItem> result = new ArrayList<>();
        if (rows != null) {
            for (DownloadTaskRow row : rows) {
                result.add(toItem(row));
            }
        }
        return result;
    }

    @Override
    public List<DownloadCleanupCandidate> findCleanupCandidates() {
        List<DownloadCleanupRow> rows = taskDao.getCleanupRows();
        List<DownloadCleanupCandidate> result = new ArrayList<>();
        if (rows != null) {
            for (DownloadCleanupRow row : rows) {
                result.add(new DownloadCleanupCandidate(row.task.episodeId, row.feedId,
                        row.episodeTitle, Boolean.TRUE.equals(row.completed), row.lastPlayedAt,
                        row.favorite, row.publishedAt));
            }
        }
        return result;
    }

    @Override
    public void moveToQueueTail(final long episodeId, final long now) {
        write(() -> {
            taskDao.moveToQueueTail(episodeId, now);
            return null;
        });
    }

    @Override
    public long getFeedIdOfEpisode(long episodeId) {
        com.localpodcast.core.database.entity.EpisodeEntity episode = episodeDao.findById(episodeId);
        return episode == null ? 0L : episode.feedId;
    }

    @Override
    public String findLocalFilePath(long episodeId) {
        DownloadTaskEntity task = taskDao.findByEpisode(episodeId);
        if (task == null || task.state != DownloadState.COMPLETED) {
            return null;
        }
        if (task.localPath == null || task.localPath.trim().isEmpty()) {
            return null;
        }
        File file = new File(task.localPath);
        return file.isFile() && file.canRead() ? task.localPath : null;
    }

    // ------------------------------------------------------------ 状态写入

    @Override
    public void markQueued(final long episodeId, final long now) {
        write(() -> {
            DownloadTaskEntity task = taskDao.findByEpisode(episodeId);
            if (task != null && task.state == DownloadState.COMPLETED) {
                // 已完成的任务不重复入队。
                return null;
            }
            if (task == null) {
                task = new DownloadTaskEntity();
                task.episodeId = episodeId;
                task.createdAt = now;
            }
            task.state = DownloadState.QUEUED;
            task.updatedAt = now;
            task.errorMessage = null;
            taskDao.upsert(task);
            return null;
        });
    }

    @Override
    public void markQueuedWithReason(final long episodeId, final String reason, final long now) {
        write(() -> {
            DownloadTaskEntity task = taskDao.findByEpisode(episodeId);
            if (task != null && task.state == DownloadState.COMPLETED) {
                // 已完成的任务不因等待网络而回退到排队中。
                return null;
            }
            if (task == null) {
                task = new DownloadTaskEntity();
                task.episodeId = episodeId;
                task.createdAt = now;
            }
            task.state = DownloadState.QUEUED;
            task.updatedAt = now;
            task.errorMessage = reason;
            taskDao.upsert(task);
            return null;
        });
    }

    @Override
    public void markDownloading(long episodeId, long now) {
        updateState(episodeId, DownloadState.DOWNLOADING, now);
    }

    @Override
    public void markPaused(long episodeId, long now) {
        updateState(episodeId, DownloadState.PAUSED, now);
    }

    @Override
    public void markFailed(long episodeId, String reason, long now) {
        write(() -> {
            taskDao.markFailed(episodeId, reason, now);
            return null;
        });
    }

    @Override
    public void markCompleted(long episodeId, String localPath, long totalBytes, String etag,
                              String lastModified, long now) {
        write(() -> {
            taskDao.markCompleted(episodeId, totalBytes, totalBytes, localPath, etag, lastModified, now);
            return null;
        });
    }

    @Override
    public void updateProgress(long episodeId, long bytesDownloaded, long totalBytes, String localPath,
                               String etag, String lastModified, long now) {
        write(() -> {
            taskDao.updateProgress(episodeId, bytesDownloaded, totalBytes, localPath, etag,
                    lastModified, now);
            return null;
        });
    }

    @Override
    public void removeTask(long episodeId) {
        write(() -> {
            taskDao.deleteByEpisode(episodeId);
            return null;
        });
    }

    @Override
    public void touchAccessed(long episodeId, long now) {
        write(() -> {
            taskDao.touchAccessed(episodeId, now);
            return null;
        });
    }

    @Override
    public int incrementAttempt(long episodeId, long now) {
        return write(() -> {
            taskDao.incrementAttempt(episodeId, now);
            DownloadTaskEntity task = taskDao.findByEpisode(episodeId);
            return task == null ? 0 : task.attemptCount;
        });
    }

    @Override
    public void resetAttempt(long episodeId, long now) {
        write(() -> {
            taskDao.resetAttempt(episodeId, now);
            return null;
        });
    }

    @Override
    public int resetStaleDownloading(final long now) {
        return write(() -> taskDao.resetStaleDownloading(now));
    }

    @Override
    public boolean tryAdmit(final long episodeId, final int maxConcurrent, final long now) {
        return write(() -> {
            DownloadTaskEntity task = taskDao.findByEpisode(episodeId);
            if (task == null) {
                return Boolean.FALSE;
            }
            if (task.state == DownloadState.COMPLETED || task.state == DownloadState.FAILED
                    || task.state == DownloadState.PAUSED) {
                return Boolean.FALSE;
            }
            if (taskDao.countDownloadingExcept(episodeId) >= maxConcurrent) {
                // 并发名额已满：保持排队。
                return Boolean.FALSE;
            }
            if (task.state == DownloadState.QUEUED) {
                Long head = taskDao.getOldestQueuedEpisodeId();
                if (head == null || head.longValue() != episodeId) {
                    // 队列前面还有更早的任务：保持排队，等待前面的任务先启动。
                    return Boolean.FALSE;
                }
            }
            task.state = DownloadState.DOWNLOADING;
            task.updatedAt = now;
            taskDao.upsert(task);
            return Boolean.TRUE;
        });
    }

    // ------------------------------------------------------------ 内部实现

    /** 更新任务状态。 */
    private void updateState(final long episodeId, final DownloadState state, final long now) {
        write(() -> {
            taskDao.updateState(episodeId, state.name(), now);
            return null;
        });
    }

    /** 任务联表行转领域条目。 */
    private static DownloadTaskItem toItem(DownloadTaskRow row) {
        DownloadTaskEntity task = row.task;
        return new DownloadTaskItem(task.episodeId, row.feedId, row.episodeTitle, row.feedTitle,
                task.state, task.bytesDownloaded, task.totalBytes, task.localPath,
                task.errorMessage, task.attemptCount, task.createdAt, task.updatedAt,
                task.lastAccessedAt, task.etag, task.lastModified);
    }

    /** 候选剧集行转领域模型。 */
    private static DownloadCandidate toCandidate(DownloadCandidateRow row) {
        MediaKind kind = MediaKind.AUDIO;
        if (row.mediaKind != null) {
            try {
                kind = MediaKind.valueOf(row.mediaKind);
            } catch (IllegalArgumentException ignored) {
                kind = MediaKind.AUDIO;
            }
        }
        return new DownloadCandidate(row.episodeId, row.feedId, row.title, row.publishedAt,
                row.addedAt, kind, row.sizeBytes);
    }

    /** 任务列表映射为领域条目。 */
    private static LiveData<List<DownloadTaskItem>> mapTasks(LiveData<List<DownloadTaskRow>> source) {
        MediatorLiveData<List<DownloadTaskItem>> result = new MediatorLiveData<>();
        result.addSource(source, rows -> {
            List<DownloadTaskItem> items = new ArrayList<>();
            if (rows != null) {
                for (DownloadTaskRow row : rows) {
                    items.add(toItem(row));
                }
            }
            result.setValue(Collections.unmodifiableList(items));
        });
        return result;
    }

    /** 已用空间映射：按本地文件实际大小汇总，在后台线程计算。 */
    private LiveData<Long> mapUsedBytes(LiveData<List<DownloadTaskRow>> source) {
        MediatorLiveData<Long> result = new MediatorLiveData<>();
        result.addSource(source, rows -> {
            List<DownloadTaskRow> snapshot = rows == null
                    ? Collections.emptyList() : new ArrayList<>(rows);
            statsExecutor.execute(() -> result.postValue(computeUsedBytes(snapshot)));
        });
        return result;
    }

    /** 汇总已用空间：完成态统计最终文件，进行中统计分片文件。 */
    static long computeUsedBytes(List<DownloadTaskRow> rows) {
        long total = 0L;
        if (rows == null) {
            return total;
        }
        for (DownloadTaskRow row : rows) {
            DownloadTaskEntity task = row.task;
            if (task == null || task.localPath == null || task.localPath.trim().isEmpty()) {
                continue;
            }
            if (task.state == DownloadState.COMPLETED) {
                total += lengthOf(task.localPath);
            } else {
                total += lengthOf(task.localPath + PART_SUFFIX);
            }
        }
        return total;
    }

    /** 文件大小；文件不存在时为 0。 */
    private static long lengthOf(String path) {
        try {
            File file = new File(path);
            return file.exists() ? Math.max(0L, file.length()) : 0L;
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    /** 写队列提交并等待结果。 */
    private <T> T write(Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("下载任务写操作失败", e);
        }
    }
}
