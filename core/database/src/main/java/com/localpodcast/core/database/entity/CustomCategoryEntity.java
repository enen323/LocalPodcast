package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * 用户自定义分类定义表。
 */
@Entity(tableName = "custom_categories")
public class CustomCategoryEntity {

    @NonNull
    @PrimaryKey
    @ColumnInfo(name = "name")
    public String name = "";

    @ColumnInfo(name = "sort_order", defaultValue = "0")
    public int sortOrder;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
