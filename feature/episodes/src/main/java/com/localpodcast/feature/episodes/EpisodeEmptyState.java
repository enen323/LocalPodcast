package com.localpodcast.feature.episodes;

/**
 * 剧集列表的空状态类型。
 */
public enum EpisodeEmptyState {

    /** 不是空状态。 */
    NONE,

    /** 该订阅下没有剧集。 */
    NO_EPISODES,

    /** 搜索没有结果。 */
    NO_RESULTS,

    /** 当前分类下没有剧集。 */
    NO_CATEGORY,

    /** 没有收藏。 */
    NO_FAVORITES
}
