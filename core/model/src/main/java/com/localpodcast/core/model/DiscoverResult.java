package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 在线目录查询结果。
 */
public final class DiscoverResult {

    /** 查询状态。 */
    public enum Status {
        SUCCESS,
        FAILED
    }

    private final Status status;
    private final List<DiscoverItem> items;
    private final String message;

    private DiscoverResult(Status status, List<DiscoverItem> items, String message) {
        this.status = status;
        this.items = items == null ? Collections.emptyList() : Collections.unmodifiableList(items);
        this.message = message;
    }

    public static DiscoverResult success(List<DiscoverItem> items) {
        return new DiscoverResult(Status.SUCCESS,
                items == null ? new ArrayList<>() : new ArrayList<>(items), null);
    }

    public static DiscoverResult failed(String message) {
        return new DiscoverResult(Status.FAILED, Collections.emptyList(), message);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public List<DiscoverItem> getItems() {
        return items;
    }

    public String getMessage() {
        return message;
    }
}
