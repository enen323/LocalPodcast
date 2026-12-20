package com.localpodcast.feature.episodes;

import com.localpodcast.core.model.EpisodeItem;

import java.util.Collections;
import java.util.List;

/**
 * 剧集列表界面状态（不可变）。
 */
public final class EpisodeListUiState {

    private final List<EpisodeItem> items;
    private final boolean loading;
    private final boolean loadingMore;
    private final boolean hasMore;
    private final int totalCount;
    private final EpisodeEmptyState emptyState;

    public EpisodeListUiState(List<EpisodeItem> items, boolean loading, boolean loadingMore,
                              boolean hasMore, int totalCount, EpisodeEmptyState emptyState) {
        this.items = items == null
                ? Collections.emptyList() : Collections.unmodifiableList(items);
        this.loading = loading;
        this.loadingMore = loadingMore;
        this.hasMore = hasMore;
        this.totalCount = totalCount;
        this.emptyState = emptyState == null ? EpisodeEmptyState.NONE : emptyState;
    }

    /** 已加载的剧集条目。 */
    public List<EpisodeItem> getItems() {
        return items;
    }

    /** 是否处于首次加载状态。 */
    public boolean isLoading() {
        return loading;
    }

    /** 是否处于追加加载状态。 */
    public boolean isLoadingMore() {
        return loadingMore;
    }

    /** 是否还有更多剧集。 */
    public boolean hasMore() {
        return hasMore;
    }

    /** 满足当前条件的剧集总数。 */
    public int getTotalCount() {
        return totalCount;
    }

    /** 空状态类型。 */
    public EpisodeEmptyState getEmptyState() {
        return emptyState;
    }

    /** 是否为空列表。 */
    public boolean isEmpty() {
        return items.isEmpty();
    }
}
