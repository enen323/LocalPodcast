package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 订阅源解析结果。
 *
 * <p>解析成功时包含订阅元数据与剧集列表；整体 XML 损坏时返回 {@link Status#ERROR} 与错误信息，
 * 不抛异常，调用方据此保持本地已有数据不变。
 */
public final class ParseResult {

    /** 解析状态。 */
    public enum Status {
        /** 解析成功（可能包含被跳过的条目）。 */
        SUCCESS,
        /** 整体解析失败。 */
        ERROR
    }

    private final Status status;
    private final Feed feed;
    private final List<Episode> episodes;
    private final List<SkippedItem> skippedItems;
    private final String errorMessage;

    private ParseResult(Status status, Feed feed, List<Episode> episodes,
                        List<SkippedItem> skippedItems, String errorMessage) {
        this.status = status;
        this.feed = feed;
        this.episodes = episodes == null ? Collections.emptyList() : Collections.unmodifiableList(episodes);
        this.skippedItems = skippedItems == null
                ? Collections.emptyList() : Collections.unmodifiableList(skippedItems);
        this.errorMessage = errorMessage;
    }

    /** 构造成功结果。 */
    public static ParseResult success(Feed feed, List<Episode> episodes, List<SkippedItem> skippedItems) {
        return new ParseResult(Status.SUCCESS, feed,
                episodes == null ? new ArrayList<>() : new ArrayList<>(episodes),
                skippedItems == null ? new ArrayList<>() : new ArrayList<>(skippedItems), null);
    }

    /** 构造失败结果。 */
    public static ParseResult error(String errorMessage) {
        return new ParseResult(Status.ERROR, null, new ArrayList<>(), new ArrayList<>(), errorMessage);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    /** 订阅元数据，失败时为 null。 */
    public Feed getFeed() {
        return feed;
    }

    /** 成功解析的剧集列表。 */
    public List<Episode> getEpisodes() {
        return episodes;
    }

    /** 被跳过的条目。 */
    public List<SkippedItem> getSkippedItems() {
        return skippedItems;
    }

    /** 失败原因，成功时为 null。 */
    public String getErrorMessage() {
        return errorMessage;
    }
}
