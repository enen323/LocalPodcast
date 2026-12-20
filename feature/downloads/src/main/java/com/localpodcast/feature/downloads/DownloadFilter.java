package com.localpodcast.feature.downloads;

import com.localpodcast.core.model.DownloadState;

/**
 * 下载列表的筛选口径。
 */
public enum DownloadFilter {

    /** 全部任务。 */
    ALL(null),

    /** 下载中。 */
    DOWNLOADING(DownloadState.DOWNLOADING),

    /** 排队中。 */
    QUEUED(DownloadState.QUEUED),

    /** 已暂停。 */
    PAUSED(DownloadState.PAUSED),

    /** 已完成。 */
    COMPLETED(DownloadState.COMPLETED),

    /** 失败。 */
    FAILED(DownloadState.FAILED);

    private final DownloadState state;

    DownloadFilter(DownloadState state) {
        this.state = state;
    }

    /** 对应的下载状态；{@link #ALL} 为 null。 */
    public DownloadState getState() {
        return state;
    }

    /** 是否匹配指定状态。 */
    public boolean matches(DownloadState candidate) {
        return state == null || state == candidate;
    }
}
