package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.CustomCategoryEntity;

import java.util.List;

/**
 * 用户自定义分类定义的读写接口。
 */
@Dao
public interface CustomCategoryDao {

    @Query("SELECT * FROM custom_categories ORDER BY sort_order ASC, name ASC")
    LiveData<List<CustomCategoryEntity>> observeAll();

    @Query("SELECT * FROM custom_categories ORDER BY sort_order ASC, name ASC")
    List<CustomCategoryEntity> getAll();

    @Query("SELECT * FROM custom_categories WHERE name = :name")
    CustomCategoryEntity find(String name);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(CustomCategoryEntity entity);

    @Query("UPDATE custom_categories SET name = :newName WHERE name = :oldName")
    void rename(String oldName, String newName);

    @Query("UPDATE custom_categories SET sort_order = :sortOrder WHERE name = :name")
    void updateSortOrder(String name, int sortOrder);

    @Query("DELETE FROM custom_categories WHERE name = :name")
    void delete(String name);
}
