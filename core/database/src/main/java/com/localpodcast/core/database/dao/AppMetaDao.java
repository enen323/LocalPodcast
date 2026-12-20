package com.localpodcast.core.database.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.AppMetaEntity;

/**
 * 通用键值元数据的读写接口。
 */
@Dao
public interface AppMetaDao {

    @Query("SELECT * FROM app_meta WHERE key = :key")
    AppMetaEntity find(String key);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(AppMetaEntity meta);

    @Query("DELETE FROM app_meta WHERE key = :key")
    void delete(String key);
}
