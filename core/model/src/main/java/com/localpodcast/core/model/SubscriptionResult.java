package com.localpodcast.core.model;

/**
 * 添加订阅的结果。
 */
public final class SubscriptionResult {

    /** 添加结果状态。 */
    public enum Status {
        /** 添加成功。 */
        SUBSCRIBED,
        /** 已订阅（规范化地址相同）。 */
        DUPLICATE,
        /** 地址非法（空白或非 http/https）。 */
        INVALID_URL,
        /** 抓取或解析失败。 */
        FAILED
    }

    private final Status status;
    private final long feedId;
    private final String message;

    private SubscriptionResult(Status status, long feedId, String message) {
        this.status = status;
        this.feedId = feedId;
        this.message = message;
    }

    /** 添加成功。 */
    public static SubscriptionResult subscribed(long feedId) {
        return new SubscriptionResult(Status.SUBSCRIBED, feedId, null);
    }

    /** 重复订阅。 */
    public static SubscriptionResult duplicate(long feedId) {
        return new SubscriptionResult(Status.DUPLICATE, feedId, "该订阅已存在");
    }

    /** 地址非法。 */
    public static SubscriptionResult invalidUrl(String message) {
        return new SubscriptionResult(Status.INVALID_URL, 0L, message);
    }

    /** 抓取或解析失败。 */
    public static SubscriptionResult failed(String message) {
        return new SubscriptionResult(Status.FAILED, 0L, message);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isSubscribed() {
        return status == Status.SUBSCRIBED;
    }

    public boolean isDuplicate() {
        return status == Status.DUPLICATE;
    }

    public boolean isInvalidUrl() {
        return status == Status.INVALID_URL;
    }

    public boolean isFailed() {
        return status == Status.FAILED;
    }

    /** 订阅 id，成功或重复时有效。 */
    public long getFeedId() {
        return feedId;
    }

    /** 可直接展示给用户的提示信息。 */
    public String getMessage() {
        return message;
    }
}
