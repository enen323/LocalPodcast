package com.localpodcast.core.model;

/**
 * 剧集主媒体类型（依据 enclosure 的 MIME 推导）。
 *
 * <p>取自计划书第 5 节数据模型，本期只用于识别与展示。
 */
public enum MediaKind {

    /** 音频（绝大多数播客）。 */
    AUDIO,

    /** 视频（本期不实现，仅预留扩展点）。 */
    VIDEO
}
