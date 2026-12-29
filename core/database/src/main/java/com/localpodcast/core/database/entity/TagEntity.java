package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 标签表：名称唯一，可用于笔记与收藏剧集。
 */
@Entity(tableName = "tags",
        indices = {@Index(value = {"name"}, unique = true)})
public class TagEntity {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "name")
    public String name;

    @ColumnInfo(name = "color")
    public String color;

    @ColumnInfo(name = "created_at")
    public long createdAt;
}
