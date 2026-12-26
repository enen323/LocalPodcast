package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.dao.QueueDao;
import com.localpodcast.core.database.entity.QueueItemEntity;
import com.localpodcast.core.database.entity.QueueItemRow;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * 播放队列仓库实现。
 *
 * <p>队列持久化在 {@code queue_items} 表，写操作全部进入单线程写队列串行执行；
 * 队列顺序由 {@code position} 表达，任何增删改后都会重新编号，保证位置连续。
 */
public final class PlaybackQueueRepositoryImpl implements PlaybackQueueRepository {

    private final QueueDao queueDao;
    private final WriteQueue writeQueue;
    private final Clock clock;
    private final MediatorLiveData<List<QueueEntry>> queue;

    public PlaybackQueueRepositoryImpl(QueueDao queueDao, WriteQueue writeQueue, Clock clock) {
        this.queueDao = queueDao;
        this.writeQueue = writeQueue;
        this.clock = clock;
        this.queue = new MediatorLiveData<>();
        this.queue.addSource(queueDao.observeRows(), rows -> queue.setValue(toEntries(rows)));
    }

    @Override
    public LiveData<List<QueueEntry>> observeQueue() {
        return queue;
    }

    @Override
    public List<QueueEntry> getQueue() {
        return toEntries(queueDao.getRows());
    }

    @Override
    public List<QueueEntry> getCommittedQueue() {
        try {
            // 读任务排在已提交的写任务之后执行，保证读到的是最新队列。
            return writeQueue.submitAndWait(() -> toEntries(queueDao.getRows()));
        } catch (Exception e) {
            return getQueue();
        }
    }

    @Override
    public void replaceQueue(long episodeId) {
        write(() -> {
            queueDao.clear();
            queueDao.insert(newItem(episodeId, 0));
            reindex();
            return null;
        });
    }

    @Override
    public void insertNext(long episodeId, long currentEpisodeId) {
        write(() -> {
            List<QueueItemEntity> items = queueDao.getAll();
            // 已在队列中：先移除旧位置，再插入到目标位置，避免出现重复项。
            int existingIndex = indexOfEpisode(items, episodeId);
            if (existingIndex >= 0) {
                queueDao.deleteByEpisode(episodeId);
                items.remove(existingIndex);
            }
            int currentIndex = indexOfEpisode(items, currentEpisodeId);
            int target = currentIndex < 0 ? 0 : currentIndex + 1;
            // 插入点之后的条目位置整体后移一位，保证插入顺序稳定
            // （否则与目标位置同值的条目会按 id 排序，导致插入位置不确定）。
            for (int i = target; i < items.size(); i++) {
                QueueItemEntity item = items.get(i);
                item.position = i + 1;
                queueDao.update(item);
            }
            queueDao.insert(newItem(episodeId, target));
            reindex();
            return null;
        });
    }

    @Override
    public void appendToQueue(long episodeId) {
        write(() -> {
            if (queueDao.findByEpisode(episodeId) != null) {
                return null;
            }
            queueDao.insert(newItem(episodeId, queueDao.count()));
            reindex();
            return null;
        });
    }

    @Override
    public void removeFromQueue(long episodeId) {
        write(() -> {
            queueDao.deleteByEpisode(episodeId);
            reindex();
            return null;
        });
    }

    @Override
    public void moveInQueue(int fromIndex, int toIndex) {
        write(() -> {
            List<QueueItemEntity> items = queueDao.getAll();
            if (fromIndex < 0 || fromIndex >= items.size()) {
                return null;
            }
            int target = Math.max(0, Math.min(items.size() - 1, toIndex));
            if (target == fromIndex) {
                return null;
            }
            QueueItemEntity moved = items.remove(fromIndex);
            items.add(target, moved);
            for (int i = 0; i < items.size(); i++) {
                QueueItemEntity item = items.get(i);
                if (item.position != i) {
                    item.position = i;
                    queueDao.update(item);
                }
            }
            return null;
        });
    }

    @Override
    public void clearQueue() {
        write(() -> {
            queueDao.clear();
            return null;
        });
    }

    // -------------------------------------------------------------- 内部实现

    /** 新建队列项。 */
    private QueueItemEntity newItem(long episodeId, int position) {
        QueueItemEntity entity = new QueueItemEntity();
        entity.episodeId = episodeId;
        entity.position = position;
        entity.addedAt = clock.nowMillis();
        return entity;
    }

    /** 重排后重新编号，使位置保持连续。 */
    private void reindex() {
        List<QueueItemEntity> items = queueDao.getAll();
        for (int i = 0; i < items.size(); i++) {
            QueueItemEntity item = items.get(i);
            if (item.position != i) {
                item.position = i;
                queueDao.update(item);
            }
        }
    }

    private static int indexOfEpisode(List<QueueItemEntity> items, long episodeId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).episodeId == episodeId) {
                return i;
            }
        }
        return -1;
    }

    private static List<QueueEntry> toEntries(List<QueueItemRow> rows) {
        List<QueueEntry> entries = new ArrayList<>();
        if (rows == null) {
            return entries;
        }
        for (QueueItemRow row : rows) {
            entries.add(new QueueEntry(row.episodeId, row.title, row.feedTitle, row.position,
                    row.addedAt, row.durationMs == null ? 0L : row.durationMs));
        }
        return entries;
    }

    private <T> T write(Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("队列写操作失败", e);
        }
    }
}
