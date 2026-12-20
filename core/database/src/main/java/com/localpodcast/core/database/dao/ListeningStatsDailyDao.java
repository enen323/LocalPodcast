package com.localpodcast.core.database.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.localpodcast.core.database.entity.ListeningStatsDailyEntity;

import java.util.List;

/**
 * 按本地日聚合的收听统计读写接口。
 */
@Dao
public interface ListeningStatsDailyDao {

    /** 查询某本地日某订阅的聚合记录；没有记录时返回 null。 */
    @Query("SELECT * FROM listening_stats_daily"
            + " WHERE day_start_ms = :dayStartMs AND feed_id = :feedId")
    ListeningStatsDailyEntity find(long dayStartMs, long feedId);

    /** 写入聚合记录。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(ListeningStatsDailyEntity entity);

    /** 更新聚合记录。 */
    @Update
    void update(ListeningStatsDailyEntity entity);

    /** 全部按日聚合记录（按本地日升序）。 */
    @Query("SELECT * FROM listening_stats_daily ORDER BY day_start_ms ASC, feed_id ASC")
    List<ListeningStatsDailyEntity> getAll();

    /** 删除全部按日聚合记录（测试与数据清理用）。 */
    @Query("DELETE FROM listening_stats_daily")
    int deleteAll();
}
