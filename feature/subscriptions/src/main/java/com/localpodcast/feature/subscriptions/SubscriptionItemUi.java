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
    private final String lastErrorType;
    private final int consecutiveFailures;
    private final Long lastHealthCheckAt;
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
        this.lastErrorType = feed.lastErrorType;
        this.consecutiveFailures = feed.consecutiveFailures;
        this.lastHealthCheckAt = feed.lastHealthCheckAt;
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

    /** 上次失败的错误类别名称，没有错误时为 null。 */
    public String getLastErrorType() {
        return lastErrorType;
    }

    /** 连续失败次数。 */
    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    /** 上次健康检查时间。 */
    public Long getLastHealthCheckAt() {
        return lastHealthCheckAt;
    }

    /** 健康状态标签（正常 / 异常 N 次 / 已失效）。 */
    public String getHealthLabel() {
        com.localpodcast.core.model.FeedHealth.Status status =
                com.localpodcast.core.model.FeedHealth.statusOf(consecutiveFailures);
        switch (status) {
            case BROKEN:
                return "源状态：已失效（连续失败 " + consecutiveFailures + " 次）";
            case DEGRADED:
                return "源状态：异常 " + consecutiveFailures + " 次";
            default:
                return "源状态：正常";
        }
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
