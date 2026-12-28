package com.localpodcast.core.model;

/**
 * 订阅的分类标签及其来源（FEED = 订阅源/OPML，USER = 用户手动指定）。
 */
public final class CategoryTag {

    public static final String ORIGIN_FEED = "FEED";
    public static final String ORIGIN_USER = "USER";

    private final String name;
    private final String origin;

    public CategoryTag(String name, String origin) {
        this.name = name;
        this.origin = origin;
    }

    public String getName() {
        return name;
    }

    public String getOrigin() {
        return origin;
    }

    public boolean isUser() {
        return ORIGIN_USER.equals(origin);
    }
}
