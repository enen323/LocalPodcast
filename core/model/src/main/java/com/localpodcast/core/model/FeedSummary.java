package com.localpodcast.core.model;

/**
 * 订阅首页列表条目：订阅本体 + 未听数量 + 最近剧集时间。
 */
public final class FeedSummary {

    private final Feed feed;
    private final int unreadCount;
    private final Long latestEpisodeAt;

    public FeedSummary(Feed feed, int unreadCount, Long latestEpisodeAt) {
        this.feed = feed;
        this.unreadCount = unreadCount;
        this.latestEpisodeAt = latestEpisodeAt;
    }

    public Feed getFeed() {
        return feed;
    }

    /** 未听剧集数量。 */
    public int getUnreadCount() {
        return unreadCount;
    }

    /** 最近剧集发布时间，没有剧集时为 null。 */
    public Long getLatestEpisodeAt() {
        return latestEpisodeAt;
    }

    /** 是否存在未听剧集。 */
    public boolean hasUnread() {
        return unreadCount > 0;
    }
}
