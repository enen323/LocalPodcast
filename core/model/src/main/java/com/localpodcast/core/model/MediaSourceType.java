package com.localpodcast.core.model;

/**
 * 播放源类型：决定剧集以何种媒体源播放。
 *
 * <p>本地已下载文件优先于网络流；视频剧集只识别不播放（见计划的视频扩展目标）。
 */
public enum MediaSourceType {

    /** 已下载的本地文件。 */
    LOCAL_FILE,

    /** 普通网络流（渐进式媒体）。 */
    STREAM,

    /** HLS 音频流（m3u8）。 */
    HLS_STREAM,

    /** 视频源：当前版本不播放，只提示。 */
    VIDEO_UNSUPPORTED,

    /** 没有可用的媒体地址。 */
    UNPLAYABLE;

    /** 是否可以播放。 */
    public boolean isPlayable() {
        return this == LOCAL_FILE || this == STREAM || this == HLS_STREAM;
    }
}
