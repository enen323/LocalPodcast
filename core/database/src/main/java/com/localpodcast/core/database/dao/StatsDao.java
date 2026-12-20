package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;

import com.localpodcast.core.database.entity.FeedListeningStatRow;
import com.localpodcast.core.database.entity.PlaybackHistoryRow;
import com.localpodcast.core.database.entity.UnplayedEpisodeRow;

import java.util.List;

/**
 * 统计聚合查询。
 *
 * <p>累计、今日与近 7 日时长都来自 {@code listening_stats_daily}（按本地日聚合），
 * 因此清空播放历史不会影响统计；订阅排行直接读取该表，取消订阅后排行仍保留快照标题。
 */
@Dao
public interface StatsDao {

    /** 累计收听时长（毫秒）。 */
    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM listening_stats_daily")
    LiveData<Long> observeTotalListenedMs();

    /** 累计收听时长（毫秒，阻塞读）。 */
    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM listening_stats_daily")
    long getTotalListenedMs();

    /** 指定本地日当天的收听时长（毫秒，阻塞读）。 */
    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM listening_stats_daily"
            + " WHERE day_start_ms = :dayStartMs")
    long getListenedMsForDay(long dayStartMs);

    /** 指定本地日区间内的收听时长（毫秒，阻塞读）。 */
    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM listening_stats_daily"
            + " WHERE day_start_ms >= :fromDayStartMs AND day_start_ms <= :toDayStartMs")
    long getListenedMsBetween(long fromDayStartMs, long toDayStartMs);

    /** 指定本地日当天的收听时长（毫秒）。 */
    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM listening_stats_daily"
            + " WHERE day_start_ms = :dayStartMs")
    LiveData<Long> observeListenedMsForDay(long dayStartMs);

    /** 指定本地日区间内的收听时长（毫秒）；用于近 7 日窗口。 */
    @Query("SELECT COALESCE(SUM(listened_ms), 0) FROM listening_stats_daily"
            + " WHERE day_start_ms >= :fromDayStartMs AND day_start_ms <= :toDayStartMs")
    LiveData<Long> observeListenedMsBetween(long fromDayStartMs, long toDayStartMs);

    /** 订阅收听排行：按时长倒序，标题取最近一次聚合的快照。 */
    @Query("SELECT s.feed_id AS feed_id,"
            + " (SELECT d.feed_title FROM listening_stats_daily d"
            + "   WHERE d.feed_id = s.feed_id ORDER BY d.day_start_ms DESC LIMIT 1) AS feed_title,"
            + " SUM(s.listened_ms) AS listened_ms"
            + " FROM listening_stats_daily s"
            + " GROUP BY s.feed_id"
            + " ORDER BY listened_ms DESC, s.feed_id ASC")
    LiveData<List<FeedListeningStatRow>> observeFeedRanking();

    /**
     * 未听列表：未完成（没有进度记录或 {@code completed=0}）的已订阅剧集，
     * 按发布时间倒序，同一时间按 id 倒序。
     */
    @Query("SELECT e.id AS episode_id, e.title AS title, e.feed_id AS feed_id,"
            + " f.title AS feed_title, e.published_at AS published_at,"
            + " e.duration_ms AS duration_ms, COALESCE(p.position_ms, 0) AS position_ms"
            + " FROM episodes e"
            + " LEFT JOIN playback_progress p ON p.episode_id = e.id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " WHERE e.in_feed = 1 AND (p.completed IS NULL OR p.completed = 0)"
            + " ORDER BY e.published_at DESC, e.id DESC")
    LiveData<List<UnplayedEpisodeRow>> observeUnplayedEpisodes();

    /**
     * 播放历史：按剧集合并会话，按最近播放倒序。
     *
     * <p>内连接剧集表，取消订阅后已删除的剧集不会出现在历史中，但累计统计仍然保留。
     */
    @Query("SELECT s.episode_id AS episode_id, MAX(e.title) AS title, MAX(e.feed_id) AS feed_id,"
            + " MAX(f.title) AS feed_title, MAX(e.published_at) AS published_at,"
            + " MAX(e.duration_ms) AS duration_ms, MAX(e.image_url) AS image_url,"
            + " MAX(s.started_at) AS last_listened_at, COUNT(*) AS session_count,"
            + " SUM(s.listened_ms) AS total_listened_ms,"
            + " (SELECT ls.max_position_ms FROM listening_sessions ls"
            + "   WHERE ls.episode_id = s.episode_id ORDER BY ls.started_at DESC LIMIT 1)"
            + "   AS last_position_ms"
            + " FROM listening_sessions s"
            + " INNER JOIN episodes e ON e.id = s.episode_id"
            + " LEFT JOIN feeds f ON f.id = e.feed_id"
            + " GROUP BY s.episode_id"
            + " ORDER BY MAX(s.started_at) DESC, s.episode_id DESC")
    LiveData<List<PlaybackHistoryRow>> observeHistory();
}
