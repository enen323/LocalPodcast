package com.localpodcast.core.model;

/**
 * 剧集列表的筛选口径。
 *
 * <p>各口径与列表查询使用同一套条件，保证筛选结果与计数一致。
 */
public enum EpisodeFilter {

    /** 全部剧集。 */
    ALL,

    /** 未听：没有播放进度记录，或进度未标记为已完成。 */
    UNPLAYED,

    /** 已下载：下载任务已完成，且本地文件校验存在。 */
    DOWNLOADED,

    /** 收藏。 */
    FAVORITE
}
