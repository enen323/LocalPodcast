package com.localpodcast.core.model;

/**
 * 订阅源（主源 / 备用源）领域模型。
 */
public final class FeedSource {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_STANDBY = "STANDBY";
    public static final String STATUS_BROKEN = "BROKEN";

    public final long id;
    public final long feedId;
    public final String url;
    public final int priority;
    public final String status;
    public final String lastError;
    public final Long lastSuccessAt;

    public FeedSource(long id, long feedId, String url, int priority, String status,
                      String lastError, Long lastSuccessAt) {
        this.id = id;
        this.feedId = feedId;
        this.url = url;
        this.priority = priority;
        this.status = status;
        this.lastError = lastError;
        this.lastSuccessAt = lastSuccessAt;
    }

    public boolean isPrimary() {
        return STATUS_ACTIVE.equals(status);
    }
}
