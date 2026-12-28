package com.localpodcast.feature.subscriptions;

import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.FeedSummary;

import java.util.Collections;
import java.util.List;

/**
 * 订阅首页的界面状态（不可变）。
 */
public final class SubscriptionsUiState {

    private final List<FeedSummary> feeds;
    private final List<FeedSummary> visibleFeeds;
    private final List<Category> categories;
    private final String selectedCategory;
    private final boolean refreshing;
    private final String errorMessage;
    private final boolean discoverAvailable;

    public SubscriptionsUiState(List<FeedSummary> feeds, List<FeedSummary> visibleFeeds,
                                List<Category> categories, String selectedCategory,
                                boolean refreshing, String errorMessage) {
        this(feeds, visibleFeeds, categories, selectedCategory, refreshing, errorMessage, false);
    }

    public SubscriptionsUiState(List<FeedSummary> feeds, List<FeedSummary> visibleFeeds,
                                List<Category> categories, String selectedCategory,
                                boolean refreshing, String errorMessage,
                                boolean discoverAvailable) {
        this.feeds = unmodifiable(feeds);
        this.visibleFeeds = unmodifiable(visibleFeeds);
        this.categories = unmodifiable(categories);
        this.selectedCategory = selectedCategory;
        this.refreshing = refreshing;
        this.errorMessage = errorMessage;
        this.discoverAvailable = discoverAvailable;
    }

    /** 全部订阅。 */
    public List<FeedSummary> getFeeds() {
        return feeds;
    }

    /** 当前分类筛选后可见的订阅。 */
    public List<FeedSummary> getVisibleFeeds() {
        return visibleFeeds;
    }

    /** 已订阅的分类及数量。 */
    public List<Category> getCategories() {
        return categories;
    }

    /** 当前选中的分类，null 表示全部。 */
    public String getSelectedCategory() {
        return selectedCategory;
    }

    /** 是否正在刷新。 */
    public boolean isRefreshing() {
        return refreshing;
    }

    /** 可直接展示的错误信息，没有错误时为 null。 */
    public String getErrorMessage() {
        return errorMessage;
    }

    /** 是否可以重试（有错误时为 true）。 */
    public boolean canRetry() {
        return errorMessage != null && !errorMessage.isEmpty();
    }

    /** 发现入口是否可用（总开关开启且当前有网络）。 */
    public boolean isDiscoverAvailable() {
        return discoverAvailable;
    }

    /** 是否完全没有订阅。 */
    public boolean isEmpty() {
        return feeds.isEmpty();
    }

    /** 分类筛选后没有结果（但确实有订阅）。 */
    public boolean isFilteredEmpty() {
        return !feeds.isEmpty() && visibleFeeds.isEmpty();
    }

    private static <T> List<T> unmodifiable(List<T> source) {
        return source == null ? Collections.emptyList() : Collections.unmodifiableList(source);
    }
}
