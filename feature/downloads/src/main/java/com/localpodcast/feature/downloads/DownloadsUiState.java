package com.localpodcast.feature.downloads;

import com.localpodcast.core.model.DownloadTaskItem;

import java.util.Collections;
import java.util.List;

/**
 * 下载管理页的界面状态。
 */
public final class DownloadsUiState {

    private final boolean loading;
    private final List<DownloadTaskItem> items;
    private final long usedBytes;
    private final long quotaBytes;

    public DownloadsUiState(boolean loading, List<DownloadTaskItem> items, long usedBytes,
                            long quotaBytes) {
        this.loading = loading;
        this.items = items == null ? Collections.emptyList() : items;
        this.usedBytes = usedBytes;
        this.quotaBytes = quotaBytes;
    }

    public boolean isLoading() {
        return loading;
    }

    /** 当前筛选后的任务列表。 */
    public List<DownloadTaskItem> getItems() {
        return items;
    }

    /** 已用空间（字节）。 */
    public long getUsedBytes() {
        return usedBytes;
    }

    /** 配额上限（字节）。 */
    public long getQuotaBytes() {
        return quotaBytes;
    }

    /** 是否为空列表（用于展示空态）。 */
    public boolean isEmpty() {
        return items.isEmpty();
    }
}
