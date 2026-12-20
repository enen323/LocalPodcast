package com.localpodcast.core.parser.shownotes;

/**
 * shownotes 中的时间戳链接：显示文本与对应的播放位置（毫秒）。
 */
public final class TimestampLink {

    private final String label;
    private final long positionMs;

    public TimestampLink(String label, long positionMs) {
        this.label = label;
        this.positionMs = positionMs;
    }

    /** 显示文本，例如 {@code 00:12:30}。 */
    public String getLabel() {
        return label;
    }

    /** 对应的播放位置（毫秒）。 */
    public long getPositionMs() {
        return positionMs;
    }

    @Override
    public String toString() {
        return label + "@" + positionMs;
    }
}
