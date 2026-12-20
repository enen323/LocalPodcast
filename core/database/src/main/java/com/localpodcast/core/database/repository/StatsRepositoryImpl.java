package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.FeedListeningStatRow;
import com.localpodcast.core.database.entity.ListeningSessionEntity;
import com.localpodcast.core.database.entity.ListeningStatsDailyEntity;
import com.localpodcast.core.database.entity.PlaybackHistoryRow;
import com.localpodcast.core.database.entity.UnplayedEpisodeRow;
import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;
import com.localpodcast.core.model.repository.StatsRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 统计仓库实现。
 *
 * <p>写入分两处：{@code listening_sessions} 保存每次收听会话（播放历史的来源），
 * {@code listening_stats_daily} 保存按本地日聚合的累计时长（统计口径的事实来源）。
 * 两者在同一个事务里提交，因此不会出现"会话已记但聚合缺失"或反之的中间状态。
 *
 * <p>聚合表不与订阅建立外键，也不随播放历史清空而删除，因此取消订阅与清空历史
 * 都不会回溯扣减累计收听时长。
 */
public final class StatsRepositoryImpl implements StatsRepository {

    /** 近 7 日窗口包含的天数（含今天）。 */
    public static final int RECENT_DAYS = 7;

    private final AppDatabase database;
    private final WriteQueue writeQueue;
    private final LocalTimeProvider localTime;

    private final MediatorLiveData<StatsSummary> summary = new MediatorLiveData<>();

    private LiveData<Long> todaySource;
    private LiveData<Long> weekSource;
    private long todayMs;
    private long weekMs;
    private long totalMs;
    private int listenedEpisodeCount;
    private boolean subscribed;

    public StatsRepositoryImpl(AppDatabase database, WriteQueue writeQueue,
                               LocalTimeProvider localTime) {
        this.database = database;
        this.writeQueue = writeQueue;
        this.localTime = localTime;
    }

    // ------------------------------------------------------------ 写入

    @Override
    public void recordSession(ListeningSession session, long feedId, String feedTitle,
                              Map<Long, Long> dailyListenedMs) {
        if (session == null) {
            return;
        }
        write(() -> {
            database.runInTransaction(() -> {
                ListeningSessionEntity entity = new ListeningSessionEntity();
                entity.episodeId = session.episodeId;
                entity.startedAt = session.startedAt;
                entity.endedAt = session.endedAt;
                entity.listenedMs = session.listenedMs;
                entity.maxPositionMs = session.maxPositionMs;
                // 会话按"剧集 + 开始时间"定位：周期落库只更新既有行，没有行时插入。
                int updated = database.listeningSessionDao().updateProgress(session.episodeId,
                        session.startedAt, session.listenedMs, session.maxPositionMs,
                        session.endedAt);
                if (updated == 0) {
                    database.listeningSessionDao().insert(entity);
                }
                if (dailyListenedMs == null) {
                    return;
                }
                for (Map.Entry<Long, Long> entry : dailyListenedMs.entrySet()) {
                    Long dayStart = entry.getKey();
                    Long listened = entry.getValue();
                    if (dayStart == null || listened == null || listened <= 0L) {
                        continue;
                    }
                    accumulateDaily(dayStart, feedId, feedTitle, listened);
                }
            });
            return null;
        });
    }

    @Override
    public void clearHistory() {
        write(() -> {
            database.listeningSessionDao().deleteAll();
            return null;
        });
    }

    /**
     * 累加某本地日某订阅的收听时长。
     *
     * <p>读改写而不是数据库 UPSERT：API 26 的 SQLite 不支持 {@code ON CONFLICT DO UPDATE}。
     * 调用方保证在写队列与事务内执行，因此不存在并发覆盖。
     */
    private void accumulateDaily(long dayStartMs, long feedId, String feedTitle, long listenedMs) {
        ListeningStatsDailyEntity existing =
                database.listeningStatsDailyDao().find(dayStartMs, feedId);
        if (existing == null) {
            ListeningStatsDailyEntity entity = new ListeningStatsDailyEntity();
            entity.dayStartMs = dayStartMs;
            entity.feedId = feedId;
            entity.feedTitle = feedTitle;
            entity.listenedMs = listenedMs;
            database.listeningStatsDailyDao().upsert(entity);
            return;
        }
        existing.listenedMs += listenedMs;
        existing.feedTitle = feedTitle;
        database.listeningStatsDailyDao().update(existing);
    }

    // ------------------------------------------------------------ 读取

    @Override
    public LiveData<StatsSummary> observeSummary() {
        ensureSubscribed();
        return summary;
    }

    @Override
    public LiveData<List<FeedListeningStat>> observeFeedRanking() {
        return Transformations.map(database.statsDao().observeFeedRanking(),
                StatsRepositoryImpl::toFeedStats);
    }

    @Override
    public LiveData<List<UnplayedEpisode>> observeUnplayedEpisodes() {
        return Transformations.map(database.statsDao().observeUnplayedEpisodes(),
                StatsRepositoryImpl::toUnplayed);
    }

    @Override
    public LiveData<List<PlaybackHistoryItem>> observeHistory() {
        return Transformations.map(database.statsDao().observeHistory(),
                StatsRepositoryImpl::toHistory);
    }

    @Override
    public StatsSummary findSummary() {
        long now = localTime.nowMillis();
        long todayStart = localTime.startOfDayMillis(now);
        long weekStart = localTime.startOfDayOffsetMillis(now, -(RECENT_DAYS - 1));
        return new StatsSummary(
                database.statsDao().getListenedMsForDay(todayStart),
                database.statsDao().getListenedMsBetween(weekStart, todayStart),
                database.statsDao().getTotalListenedMs(),
                database.playbackProgressDao().getCompletedCount());
    }

    /**
     * 重新计算"今日 / 近 7 日"的时间窗口。
     *
     * <p>跨天后调用，使统计页展示的今日与近 7 日时长随日期滚动。
     */
    public void refreshWindow() {
        if (!subscribed) {
            return;
        }
        subscribeDayWindows();
    }

    // ------------------------------------------------------------ 内部实现

    /** 订阅统计概览的数据源（首次观察时建立，避免在构造阶段触碰主线程约束）。 */
    private void ensureSubscribed() {
        if (subscribed) {
            return;
        }
        subscribed = true;
        summary.addSource(database.statsDao().observeTotalListenedMs(), value -> {
            totalMs = value == null ? 0L : value;
            publishSummary();
        });
        summary.addSource(database.playbackProgressDao().observeCompletedCount(), value -> {
            listenedEpisodeCount = value == null ? 0 : value;
            publishSummary();
        });
        subscribeDayWindows();
    }

    /** 建立今日与近 7 日窗口的数据源。 */
    private void subscribeDayWindows() {
        long now = localTime.nowMillis();
        long todayStart = localTime.startOfDayMillis(now);
        long weekStart = localTime.startOfDayOffsetMillis(now, -(RECENT_DAYS - 1));
        if (todaySource != null) {
            summary.removeSource(todaySource);
        }
        if (weekSource != null) {
            summary.removeSource(weekSource);
        }
        todaySource = database.statsDao().observeListenedMsForDay(todayStart);
        weekSource = database.statsDao().observeListenedMsBetween(weekStart, todayStart);
        summary.addSource(todaySource, value -> {
            todayMs = value == null ? 0L : value;
            publishSummary();
        });
        summary.addSource(weekSource, value -> {
            weekMs = value == null ? 0L : value;
            publishSummary();
        });
        publishSummary();
    }

    /** 发布统计概览快照。 */
    private void publishSummary() {
        summary.setValue(new StatsSummary(todayMs, weekMs, totalMs, listenedEpisodeCount));
    }

    private static List<FeedListeningStat> toFeedStats(List<FeedListeningStatRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<FeedListeningStat> result = new ArrayList<>(rows.size());
        for (FeedListeningStatRow row : rows) {
            result.add(new FeedListeningStat(row.feedId, row.feedTitle, row.listenedMs));
        }
        return Collections.unmodifiableList(result);
    }

    private static List<UnplayedEpisode> toUnplayed(List<UnplayedEpisodeRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<UnplayedEpisode> result = new ArrayList<>(rows.size());
        for (UnplayedEpisodeRow row : rows) {
            result.add(new UnplayedEpisode(row.episodeId, row.title, row.feedId, row.feedTitle,
                    row.publishedAt, row.durationMs, row.positionMs));
        }
        return Collections.unmodifiableList(result);
    }

    private static List<PlaybackHistoryItem> toHistory(List<PlaybackHistoryRow> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<PlaybackHistoryItem> result = new ArrayList<>(rows.size());
        for (PlaybackHistoryRow row : rows) {
            result.add(new PlaybackHistoryItem(row.episodeId, row.title, row.feedId, row.feedTitle,
                    row.publishedAt, row.durationMs, row.imageUrl, row.lastListenedAt,
                    row.sessionCount, row.totalListenedMs, row.lastPositionMs));
        }
        return Collections.unmodifiableList(result);
    }

    private <T> T write(java.util.concurrent.Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("统计写操作失败", e);
        }
    }
}
