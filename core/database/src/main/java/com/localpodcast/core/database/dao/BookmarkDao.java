package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.localpodcast.core.database.entity.BookmarkEntity;

import java.util.List;

/**
 * 时间点书签的读写接口。
 */
@Dao
public interface BookmarkDao {

    @Query("SELECT * FROM bookmarks WHERE episode_id = :episodeId"
            + " ORDER BY position_ms ASC, id ASC")
    LiveData<List<BookmarkEntity>> observeByEpisode(long episodeId);

    @Query("SELECT * FROM bookmarks WHERE episode_id = :episodeId"
            + " ORDER BY position_ms ASC, id ASC")
    List<BookmarkEntity> getByEpisode(long episodeId);

    @Query("SELECT * FROM bookmarks WHERE id = :bookmarkId")
    BookmarkEntity findById(long bookmarkId);

    @Insert
    long insert(BookmarkEntity entity);

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    int deleteById(long bookmarkId);

    @Query("SELECT COUNT(*) FROM bookmarks")
    int count();
}
