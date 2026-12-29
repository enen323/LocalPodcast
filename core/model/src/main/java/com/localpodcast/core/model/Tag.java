package com.localpodcast.core.model;

/**
 * 标签：可同时关联到笔记与收藏剧集。
 */
public final class Tag {

    private final long id;
    private final String name;
    private final String color;
    private final long createdAt;

    public Tag(long id, String name, String color, long createdAt) {
        this.id = id;
        this.name = name == null ? "" : name;
        this.color = color == null ? "" : color;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getColor() {
        return color;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
