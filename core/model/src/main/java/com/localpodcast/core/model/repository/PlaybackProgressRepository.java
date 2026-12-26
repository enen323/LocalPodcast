package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.PlaybackProgress;

/**
 * 播放进度仓库接口。
 *
 * <p>进度落库走 Room {@code playback_progress} 表；写操作由实现内部串行化到写队列。
 */
public interface PlaybackProgressRepository {

    /** 观察某剧集的播放进度。 */
    LiveData<PlaybackProgress> observeProgress(long episodeId);

    /** 查询播放进度（阻塞读）；没有记录时返回 null。 */
    PlaybackProgress findProgress(long episodeId);

    /**
     * 查询最近播放过的剧集进度（阻塞读）。
     *
     * <p>用于进程重启或服务重建后恢复当前播放项与播放位置；没有记录时返回 null。
     */
    PlaybackProgress findMostRecentlyPlayed();

    /**
     * 保存播放进度。
     *
     * @param episodeId  剧集 id
     * @param positionMs 已播放位置（毫秒）
     * @param durationMs 媒体总时长（毫秒），未知时传 0
     * @param completed  是否已完成
     */
    void save(long episodeId, long positionMs, long durationMs, boolean completed);

    /** 标记为已完成。 */
    void markCompleted(long episodeId, long durationMs);

    /** 重置进度（重新从头播放）。 */
    void reset(long episodeId);
}
