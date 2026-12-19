package com.localpodcast.core.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;

import com.localpodcast.core.database.placeholder.M0PlaceholderEntity;

/**
 * 应用数据库入口。
 *
 * <p>M0 骨架：仅含一个占位实体，用于验证 Room annotationProcessor 链路可用
 * （会生成 {@code AppDatabase_Impl}）。真正的实体、DAO 与 schema 导出在 M1 补齐。
 */
@Database(entities = {M0PlaceholderEntity.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
}
