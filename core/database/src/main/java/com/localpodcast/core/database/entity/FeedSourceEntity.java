package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 订阅的备用/主 RSS 源：{@code priority} 越小越优先，随订阅级联删除。
 */
@Entity(tableName = "feed_sources",
        foreignKeys = @ForeignKey(entity = FeedEntity.class,
                parentColumns = "id",
                childColumns = "feed_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index("feed_id"),
                @Index(value = {"url"}, unique = true)
        })
public class FeedSourceEntity {

    /** 状态：ACTIVE（当前主源）/ STANDBY（备用源）/ BROKEN（失效）。 */
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_STANDBY = "STANDBY";
    public static final String STATUS_BROKEN = "BROKEN";

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 规范化后的订阅源地址。 */
    @NonNull
    @ColumnInfo(name = "url")
    public String url = "";

    @ColumnInfo(name = "priority", defaultValue = "0")
    public int priority;

    @ColumnInfo(name = "etag")
    public String etag;

    @ColumnInfo(name = "last_modified")
    public String lastModified;

    @NonNull
    @ColumnInfo(name = "status")
    public String status = STATUS_STANDBY;

    @ColumnInfo(name = "last_error")
    public String lastError;

    @ColumnInfo(name = "last_success_at")
    public Long lastSuccessAt;
}
