package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * 通用键值元数据表。
 */
@Entity(tableName = "app_meta")
public class AppMetaEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "key")
    public String key = "";

    @NonNull
    @ColumnInfo(name = "value")
    public String value = "";
}
