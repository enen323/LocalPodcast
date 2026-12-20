package com.localpodcast.core.model;

/**
 * 单个订阅的收听统计，用于统计页的"收听排行"。
 *
 * <p>{@code feedTitle} 是写入时的订阅标题快照：取消订阅后订阅行会被删除，
 * 但排行仍保留该订阅的历史收听时长与当时的标题。
 */
public final class FeedListeningStat {

    private final long feedId;
    private final String feedTitle;
    private final long listenedMs;

    public FeedListeningStat(long feedId, String feedTitle, long listenedMs) {
        this.feedId = feedId;
        this.feedTitle = feedTitle;
        this.listenedMs = Math.max(0L, listenedMs);
    }

    /** 订阅 id；订阅已删除时仍保留该 id。 */
    public long getFeedId() {
        return feedId;
    }

    /** 订阅标题快照。 */
    public String getFeedTitle() {
        return feedTitle;
    }

    /** 该订阅的累计收听时长（毫秒）。 */
    public long getListenedMs() {
        return listenedMs;
    }
}
