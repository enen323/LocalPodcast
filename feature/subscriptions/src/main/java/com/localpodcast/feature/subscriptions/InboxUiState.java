package com.localpodcast.feature.subscriptions;

import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.InboxItem;

import java.util.Collections;
import java.util.List;

/**
 * 收件箱界面状态（只读）。
 */
public final class InboxUiState {

    private final List<InboxItem> items;
    private final List<Category> categories;
    private final int unreadCount;
    private final String selectedCategory;
    private final boolean refreshing;
    private final boolean filtered;

    public InboxUiState(List<InboxItem> items, List<Category> categories, int unreadCount,
                        String selectedCategory, boolean refreshing) {
        this.items = items == null ? Collections.emptyList() : items;
        this.categories = categories == null ? Collections.emptyList() : categories;
        this.unreadCount = unreadCount;
        this.selectedCategory = selectedCategory;
        this.refreshing = refreshing;
        this.filtered = selectedCategory != null;
    }

    public List<InboxItem> getItems() {
        return items;
    }

    public List<Category> getCategories() {
        return categories;
    }

    public int getUnreadCount() {
        return unreadCount;
    }

    public String getSelectedCategory() {
        return selectedCategory;
    }

    public boolean isRefreshing() {
        return refreshing;
    }

    public boolean isFiltered() {
        return filtered;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }
}
