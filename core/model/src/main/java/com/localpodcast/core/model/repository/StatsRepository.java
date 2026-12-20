package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

import java.util.List;
import java.util.Map;

/**
 * 统计仓库接口：收听会话的落库、按日聚合与统计查询。
 *
 * <p>写操作由实现内部串行化到写队列；读操作走 Room LiveData，界面只读观察。
 */
public interface StatsRepository {

    /**
     * 记录一次收听会话，并更新按本地日聚合的统计。
     *
     * <p>会话行写入 {@code listening_sessions}；按日聚合写入 {@code listening_stats_daily}，
     * 后者不与订阅建立外键，因此取消订阅或清空播放历史都不会回溯扣减累计时长。
     *
     * @param session         收听会话
     * @param feedId          剧集所属订阅 id（写入时快照）
     * @param feedTitle       订阅标题（写入时快照）
     * @param dailyListenedMs 按本地日聚合的收听时长（本地日起始时间戳 → 收听毫秒）
     */
    void recordSession(ListeningSession session, long feedId, String feedTitle,
                       Map<Long, Long> dailyListenedMs);

    /** 观察统计概览：今日 / 近 7 日 / 累计收听时长与已听剧集数。 */
    LiveData<StatsSummary> observeSummary();

    /** 观察按时长排序的订阅收听排行。 */
    LiveData<List<FeedListeningStat>> observeFeedRanking();

    /** 观察未听列表（未完成的已订阅剧集，按发布时间倒序）。 */
    LiveData<List<UnplayedEpisode>> observeUnplayedEpisodes();

    /** 观察播放历史（按剧集合并，按最近播放倒序）。 */
    LiveData<List<PlaybackHistoryItem>> observeHistory();

    /** 查询统计概览（阻塞读）。 */
    StatsSummary findSummary();

    /** 清空播放历史：只删除会话记录，不影响累计统计与已听剧集数。 */
    void clearHistory();

    /**
     * 重新计算"今日 / 近 7 日"的时间窗口。
     *
     * <p>跨天后调用，使统计页展示的今日与近 7 日时长随日期滚动。
     */
    void refreshWindow();
}
