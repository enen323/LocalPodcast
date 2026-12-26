package com.localpodcast.feature.player;

import com.localpodcast.core.model.QueueEntry;

import java.util.Collections;
import java.util.List;

/**
 * 队列页界面状态（不可变快照）。
 *
 * <p>包含队列条目与当前播放项 id，界面据此高亮当前项。
 */
public final class QueueUiState {

    private final List<QueueEntry> entries;
    private final long currentEpisodeId;

    public QueueUiState(List<QueueEntry> entries, long currentEpisodeId) {
        this.entries = entries == null ? Collections.emptyList() : entries;
        this.currentEpisodeId = currentEpisodeId;
    }

    /** 队列条目（按位置升序）。 */
    public List<QueueEntry> getEntries() {
        return entries;
    }

    /** 当前播放项 id；没有播放内容时为 0。 */
    public long getCurrentEpisodeId() {
        return currentEpisodeId;
    }

    /** 队列是否为空。 */
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /** 队列长度。 */
    public int getSize() {
        return entries.size();
    }
}
