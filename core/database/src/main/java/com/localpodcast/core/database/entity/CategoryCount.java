package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;

/**
 * 分类及其订阅数量（查询投影）。
 */
public class CategoryCount {

    @ColumnInfo(name = "category")
    public String category;

    @ColumnInfo(name = "feedCount")
    public int feedCount;
}
