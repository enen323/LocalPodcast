package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.QueueEntry;

import java.util.List;

/**
 * 播放队列仓库接口。
 *
 * <p>队列持久化在 {@code queue_items} 表，杀进程或服务重建后可恢复。
 */
public interface PlaybackQueueRepository {

    /** 观察队列（按位置升序）。 */
    LiveData<List<QueueEntry>> observeQueue();

    /** 读取队列（阻塞读）。 */
    List<QueueEntry> getQueue();

    /**
     * 读取队列（阻塞读，并等待此前提交的写操作落库）。
     *
     * <p>队列写入是异步的，"写后立即读"的场景（例如装载播放列表）必须使用本方法，
     * 否则可能读到尚未落库的旧队列。
     */
    List<QueueEntry> getCommittedQueue();

    /**
     * 立即播放：清空队列并把该剧集作为唯一队列项。
     */
    void replaceQueue(long episodeId);

    /**
     * 下一首播放：插入到当前播放项之后；当前没有播放项时插入到队首。
     *
     * <p>该剧集已在队列中时会先移除旧位置再插入，不产生重复项。
     *
     * @param episodeId       要插入的剧集
     * @param currentEpisodeId 当前播放项；不在队列中时按队首处理
     */
    void insertNext(long episodeId, long currentEpisodeId);

    /**
     * 加入队列：追加到队尾。
     */
    void appendToQueue(long episodeId);

    /** 移除单个队列项。 */
    void removeFromQueue(long episodeId);

    /**
     * 拖动排序：把 {@code fromIndex} 处的条目移动到 {@code toIndex}。
     */
    void moveInQueue(int fromIndex, int toIndex);

    /** 清空队列。 */
    void clearQueue();
}
