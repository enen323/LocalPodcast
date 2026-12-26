package com.localpodcast.core.model;

/**
 * 下载任务状态机（取自计划书第 5 节 download_tasks.state）。
 */
public enum DownloadState {

    QUEUED,
    DOWNLOADING,
    PAUSED,
    FAILED,
    COMPLETED
}
