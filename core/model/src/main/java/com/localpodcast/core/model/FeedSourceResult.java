package com.localpodcast.core.model;

/**
 * 订阅源管理操作结果。
 */
public final class FeedSourceResult {

    public enum Status {
        SUCCESS,
        INVALID_URL,
        DUPLICATE,
        FAILED
    }

    private final Status status;
    private final String message;
    private final long sourceId;

    private FeedSourceResult(Status status, String message, long sourceId) {
        this.status = status;
        this.message = message;
        this.sourceId = sourceId;
    }

    public static FeedSourceResult success(long sourceId) {
        return new FeedSourceResult(Status.SUCCESS, null, sourceId);
    }

    public static FeedSourceResult invalidUrl(String message) {
        return new FeedSourceResult(Status.INVALID_URL, message, 0L);
    }

    public static FeedSourceResult duplicate() {
        return new FeedSourceResult(Status.DUPLICATE, "该源已存在", 0L);
    }

    public static FeedSourceResult failed(String message) {
        return new FeedSourceResult(Status.FAILED, message, 0L);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public String getMessage() {
        return message;
    }

    public long getSourceId() {
        return sourceId;
    }
}
