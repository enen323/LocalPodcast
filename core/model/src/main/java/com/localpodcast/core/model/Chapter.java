package com.localpodcast.core.model;

/**
 * 章节条目（Podcasting 2.0 chapters）。
 */
public final class Chapter {

    /** 未知结束时间。 */
    public static final long UNKNOWN_END = -1L;

    private final String title;
    private final long startMs;
    private final long endMs;
    private final String imageUrl;
    private final String link;

    public Chapter(String title, long startMs, long endMs, String imageUrl, String link) {
        this.title = title == null ? "" : title;
        this.startMs = startMs;
        this.endMs = endMs;
        this.imageUrl = imageUrl;
        this.link = link;
    }

    /** 章节标题。 */
    public String getTitle() {
        return title;
    }

    /** 起始时间（毫秒）。 */
    public long getStartMs() {
        return startMs;
    }

    /** 结束时间（毫秒），未知时为 {@link #UNKNOWN_END}。 */
    public long getEndMs() {
        return endMs;
    }

    /** 章节封面地址。 */
    public String getImageUrl() {
        return imageUrl;
    }

    /** 章节链接。 */
    public String getLink() {
        return link;
    }

    /** 是否覆盖给定播放位置。 */
    public boolean contains(long positionMs) {
        if (positionMs < startMs) {
            return false;
        }
        return endMs == UNKNOWN_END || positionMs < endMs;
    }
}
