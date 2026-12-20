package com.localpodcast.feature.subscriptions;

import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedSummary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 订阅列表条目（不可变）：列表渲染需要的全部信息。
 */
public final class SubscriptionItemUi {

    private final long feedId;
    private final String title;
    private final String imageUrl;
    private final String description;
    private final int unreadCount;
    private final Long latestEpisodeAt;
    private final Long lastSuccessAt;
    private final String lastError;
    private final List<String> categories;

    public SubscriptionItemUi(Feed feed, int unreadCount, Long latestEpisodeAt) {
        this.feedId = feed.id;
        this.title = feed.title == null || feed.title.trim().isEmpty() ? feed.url : feed.title;
        this.imageUrl = feed.imageUrl;
        this.description = feed.description;
        this.unreadCount = unreadCount;
        this.latestEpisodeAt = latestEpisodeAt;
        this.lastSuccessAt = feed.lastSuccessAt;
        this.lastError = feed.lastError;
        this.categories = Collections.unmodifiableList(new ArrayList<>(feed.categories));
    }

    /** 由订阅摘要构造列表条目。 */
    public static SubscriptionItemUi from(FeedSummary summary) {
        return new SubscriptionItemUi(summary.getFeed(), summary.getUnreadCount(),
                summary.getLatestEpisodeAt());
    }

    public long getFeedId() {
        return feedId;
    }

    public String getTitle() {
        return title;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getDescription() {
        return description;
    }

    /** 未听剧集数量。 */
    public int getUnreadCount() {
        return unreadCount;
    }

    /** 最近剧集发布时间。 */
    public Long getLatestEpisodeAt() {
        return latestEpisodeAt;
    }

    /** 上次成功刷新时间。 */
    public Long getLastSuccessAt() {
        return lastSuccessAt;
    }

    /** 上次刷新失败的原因，没有错误时为 null。 */
    public String getLastError() {
        return lastError;
    }

    /** 是否有未听剧集。 */
    public boolean hasUnread() {
        return unreadCount > 0;
    }

    /** 分类列表。 */
    public List<String> getCategories() {
        return categories;
    }
}
