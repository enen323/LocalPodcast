package com.localpodcast.core.model;

/**
 * 分类及其订阅数量。
 */
public class Category {

    /** 未分类的固定分类名。 */
    public static final String UNCLASSIFIED = "未分类";

    /** 分类名；无分类的订阅归入 {@link #UNCLASSIFIED}。 */
    public final String name;

    /** 该分类下的订阅数量。 */
    public final int feedCount;

    public Category(String name, int feedCount) {
        this.name = name;
        this.feedCount = feedCount;
    }

    @Override
    public String toString() {
        return name + "(" + feedCount + ")";
    }
}
