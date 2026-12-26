package com.localpodcast.core.model;

/**
 * 播放队列条目，对应 {@code queue_items} 表。
 */
public class QueueItem {

    /** 主键。 */
    public long id;

    /** 剧集 id。 */
    public long episodeId;

    /** 队列位置（升序）。 */
    public int position;

    /** 加入队列的时间戳（毫秒）。 */
    public long addedAt;
}
