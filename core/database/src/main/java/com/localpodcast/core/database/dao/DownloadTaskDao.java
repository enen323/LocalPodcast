package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.DownloadTaskEntity;

import java.util.List;

/**
 * 下载任务的读写接口。
 */
@Dao
public interface DownloadTaskDao {

    @Query("SELECT * FROM download_tasks ORDER BY created_at ASC")
    LiveData<List<DownloadTaskEntity>> observeAll();

    @Query("SELECT * FROM download_tasks WHERE episode_id = :episodeId")
    DownloadTaskEntity findByEpisode(long episodeId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DownloadTaskEntity task);

    @Query("DELETE FROM download_tasks WHERE episode_id = :episodeId")
    int deleteByEpisode(long episodeId);
}
