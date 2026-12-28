package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/**
 * 订阅分类表：{@code (feed_id, category)} 联合主键，随订阅级联删除。
 */
@Entity(tableName = "feed_categories",
        primaryKeys = {"feed_id", "category"},
        foreignKeys = @ForeignKey(entity = FeedEntity.class,
                parentColumns = "id",
                childColumns = "feed_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("feed_id")})
public class FeedCategoryEntity {

    @ColumnInfo(name = "feed_id")
    public long feedId;

    @NonNull
    @ColumnInfo(name = "category")
    public String category = "";

    /** 分类来源：FEED（订阅源/OPML）或 USER（用户手动指定）。 */
    @NonNull
    @ColumnInfo(name = "origin", defaultValue = "FEED")
    public String origin = "FEED";
}
