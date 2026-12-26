package com.localpodcast.core.model;

/**
 * 字幕条目（字幕轨上的一个时间片）。
 */
public final class SubtitleCue {

    private final long startMs;
    private final long endMs;
    private final String text;

    public SubtitleCue(long startMs, long endMs, String text) {
        this.startMs = startMs;
        this.endMs = endMs;
        this.text = text == null ? "" : text;
    }

    /** 起始时间（毫秒）。 */
    public long getStartMs() {
        return startMs;
    }

    /** 结束时间（毫秒）。 */
    public long getEndMs() {
        return endMs;
    }

    /** 字幕文本。 */
    public String getText() {
        return text;
    }

    /** 该条目是否覆盖给定播放位置。 */
    public boolean contains(long positionMs) {
        return positionMs >= startMs && positionMs < endMs;
    }
}
