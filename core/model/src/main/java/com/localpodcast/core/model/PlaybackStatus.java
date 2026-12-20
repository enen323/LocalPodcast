package com.localpodcast.core.model;

/**
 * 播放器状态。
 */
public enum PlaybackStatus {

    /** 空闲，没有播放内容。 */
    IDLE,

    /** 缓冲中。 */
    BUFFERING,

    /** 可播放。 */
    READY,

    /** 播放结束。 */
    ENDED
}
