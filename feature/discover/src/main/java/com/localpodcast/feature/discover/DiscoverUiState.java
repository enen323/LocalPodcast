package com.localpodcast.feature.discover;

import com.localpodcast.core.model.DiscoverItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 播客发现页界面状态（不可变）。
 */
public final class DiscoverUiState {

    /** 入口 / 页面可用状态。 */
    public enum Availability {
        /** 已开启且网络可用。 */
        AVAILABLE,
        /** 用户在设置中关闭了播客发现。 */
        DISABLED,
        /** 当前无网络连接。 */
        OFFLINE
    }

    private final String selectedCategory;
    private final List<DiscoverItem> items;
    private final boolean loading;
    private final String errorMessage;
    private final Availability availability;
    private final Set<String> subscribedFeedUrls;

    public DiscoverUiState(String selectedCategory, List<DiscoverItem> items, boolean loading,
                           String errorMessage, Availability availability,
                           Set<String> subscribedFeedUrls) {
        this.selectedCategory = selectedCategory;
        this.items = items == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(items));
        this.loading = loading;
        this.errorMessage = errorMessage;
        this.availability = availability == null ? Availability.AVAILABLE : availability;
        this.subscribedFeedUrls = subscribedFeedUrls == null ? Collections.emptySet()
                : Collections.unmodifiableSet(new HashSet<>(subscribedFeedUrls));
    }

    public String getSelectedCategory() {
        return selectedCategory;
    }

    public List<DiscoverItem> getItems() {
        return items;
    }

    public boolean isLoading() {
        return loading;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public boolean hasError() {
        return errorMessage != null && !errorMessage.isEmpty();
    }

    public Availability getAvailability() {
        return availability;
    }

    public boolean isAvailable() {
        return availability == Availability.AVAILABLE;
    }

    public boolean isDisabled() {
        return availability == Availability.DISABLED;
    }

    public boolean isOffline() {
        return availability == Availability.OFFLINE;
    }

    public Set<String> getSubscribedFeedUrls() {
        return subscribedFeedUrls;
    }

    /** 指定条目是否已订阅。 */
    public boolean isSubscribed(DiscoverItem item) {
        return item != null && item.hasFeedUrl()
                && subscribedFeedUrls.contains(item.getFeedUrl().trim());
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }
}
