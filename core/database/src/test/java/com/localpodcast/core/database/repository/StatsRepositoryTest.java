package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.SystemLocalTimeProvider;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.LiveDataTestSupport;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.ListeningStatsDailyEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * 统计仓库单测：按本地日聚合、订阅排行、未听列表与播放历史。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsRepositoryTest {

    /** 测试使用的固定时区（UTC+8）。 */
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 2026-12-20 12:00:00（UTC+8）。 */
    private static final long NOON = localMillis(2026, 12, 20, 12, 0, 0);

    /** 2026-12-20 23:59:59（UTC+8）。 */
    private static final long LAST_SECOND = localMillis(2026, 12, 20, 23, 59, 59);

    /** 2026-12-21 00:00:00（UTC+8）。 */
    private static final long MIDNIGHT = localMillis(2026, 12, 21, 0, 0, 0);

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private StatsRepositoryImpl repository;
    private PlaybackProgressRepositoryImpl progressRepository;
    private SystemLocalTimeProvider localTime;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        localTime = new SystemLocalTimeProvider(ZONE, () -> NOON);
        repository = new StatsRepositoryImpl(database, directQueue(), localTime);
        progressRepository = new PlaybackProgressRepositoryImpl(database.playbackProgressDao(),
                directQueue(), localTime);
    }

    @After
    public void tearDown() {
        database.close();
    }

    // ------------------------------------------------------------ 聚合口径

    @Test
    public void emptyDatabaseReportsZeroes() {
        StatsSummary summary = repository.findSummary();

        assertEquals(0L, summary.getTodayListenedMs());
        assertEquals(0L, summary.getLast7DaysListenedMs());
        assertEquals(0L, summary.getTotalListenedMs());
        assertEquals(0, summary.getListenedEpisodeCount());
    }

    @Test
    public void todayAndRecentWindowsUseLocalCalendarDays() throws Exception {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);
        long oldEpisodeId = insertEpisode(feedId, "第 2 期", NOON);

        recordSession(episodeId, feedId, "订阅", NOON, 60_000L);
        recordSession(oldEpisodeId, feedId, "订阅", NOON - 3L * 86_400_000L, 30_000L);

        StatsSummary summary = repository.findSummary();
        assertEquals(60_000L, summary.getTodayListenedMs());
        assertEquals(90_000L, summary.getLast7DaysListenedMs());
        assertEquals(90_000L, summary.getTotalListenedMs());
    }

    @Test
    public void sessionsBeforeTheRecentWindowOnlyCountTowardsTheTotal() {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);

        recordSession(episodeId, feedId, "订阅", NOON - 10L * 86_400_000L, 120_000L);

        StatsSummary summary = repository.findSummary();
        assertEquals(0L, summary.getTodayListenedMs());
        assertEquals(0L, summary.getLast7DaysListenedMs());
        assertEquals(120_000L, summary.getTotalListenedMs());
    }

    @Test
    public void midnightBoundarySplitsSessionsIntoDifferentDays() {
        long feedId = insertFeed("订阅");
        long beforeId = insertEpisode(feedId, "零点前", LAST_SECOND);
        long afterId = insertEpisode(feedId, "零点后", MIDNIGHT);

        recordSession(beforeId, feedId, "订阅", LAST_SECOND, 1_000L);
        recordSession(afterId, feedId, "订阅", MIDNIGHT, 2_000L);

        // 23:59:59 归入当天，次日 00:00:00 归入后一天。
        assertEquals(1_000L, repository.findSummary().getTodayListenedMs());
        // 近 7 日窗口截止到今天，因此次日的会话不计入窗口，但计入累计。
        assertEquals(1_000L, repository.findSummary().getLast7DaysListenedMs());
        assertEquals(3_000L, repository.findSummary().getTotalListenedMs());

        List<ListeningStatsDailyEntity> rows = database.listeningStatsDailyDao().getAll();
        assertEquals(2, rows.size());
        assertEquals(localTime.startOfDayMillis(LAST_SECOND), rows.get(0).dayStartMs);
        assertEquals(1_000L, rows.get(0).listenedMs);
        assertEquals(localTime.startOfDayMillis(MIDNIGHT), rows.get(1).dayStartMs);
        assertEquals(2_000L, rows.get(1).listenedMs);
    }

    @Test
    public void feedRankingIsSortedByDurationAndKeepsTheTitle() throws Exception {
        long feedA = insertFeed("订阅甲");
        long feedB = insertFeed("订阅乙");
        long episodeA = insertEpisode(feedA, "甲 1", NOON);
        long episodeB = insertEpisode(feedB, "乙 1", NOON);

        recordSession(episodeA, feedA, "订阅甲", NOON, 10_000L);
        recordSession(episodeB, feedB, "订阅乙", NOON, 30_000L);

        List<FeedListeningStat> ranking = LiveDataTestSupport.awaitValue(
                repository.observeFeedRanking());

        assertEquals(2, ranking.size());
        assertEquals("订阅乙", ranking.get(0).getFeedTitle());
        assertEquals(30_000L, ranking.get(0).getListenedMs());
        assertEquals("订阅甲", ranking.get(1).getFeedTitle());
        assertEquals(10_000L, ranking.get(1).getListenedMs());
    }

    @Test
    public void listenedEpisodeCountComesFromCompletedProgress() {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        progress.completed = true;
        progress.positionMs = 60_000L;
        progress.durationMs = 60_000L;
        database.playbackProgressDao().upsert(progress);

        assertEquals(1, repository.findSummary().getListenedEpisodeCount());
    }

    @Test
    public void clearingHistoryKeepsTotalsAndListenedCount() throws Exception {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        progress.completed = true;
        database.playbackProgressDao().upsert(progress);
        recordSession(episodeId, feedId, "订阅", NOON, 60_000L);

        repository.clearHistory();

        StatsSummary summary = repository.findSummary();
        assertEquals(60_000L, summary.getTotalListenedMs());
        assertEquals(60_000L, summary.getTodayListenedMs());
        assertEquals(1, summary.getListenedEpisodeCount());
        List<PlaybackHistoryItem> history = LiveDataTestSupport.awaitValue(
                repository.observeHistory());
        assertTrue(history.isEmpty());
    }

    @Test
    public void unsubscribingKeepsTheAccumulatedDuration() throws Exception {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);
        recordSession(episodeId, feedId, "订阅", NOON, 60_000L);

        database.feedDao().deleteById(feedId);

        StatsSummary summary = repository.findSummary();
        assertEquals(60_000L, summary.getTotalListenedMs());
        List<FeedListeningStat> ranking = LiveDataTestSupport.awaitValue(
                repository.observeFeedRanking());
        assertEquals(1, ranking.size());
        assertEquals("订阅", ranking.get(0).getFeedTitle());
    }

    @Test
    public void repeatedSessionUpdatesDoNotDuplicateRows() {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);

        ListeningSession session = new ListeningSession();
        session.episodeId = episodeId;
        session.startedAt = NOON;
        session.listenedMs = 5_000L;
        session.maxPositionMs = 5_000L;
        Map<Long, Long> first = new HashMap<>();
        first.put(localTime.startOfDayMillis(NOON), 5_000L);
        repository.recordSession(session, feedId, "订阅", first);

        session.listenedMs = 10_000L;
        session.maxPositionMs = 10_000L;
        Map<Long, Long> second = new HashMap<>();
        second.put(localTime.startOfDayMillis(NOON), 5_000L);
        repository.recordSession(session, feedId, "订阅", second);

        assertEquals(1, database.listeningSessionDao().getByEpisode(episodeId).size());
        assertEquals(10_000L, repository.findSummary().getTotalListenedMs());
    }

    // ------------------------------------------------------------ 未听列表

    @Test
    public void unplayedListIsSortedByPublishedTimeAndMatchesTheCount() throws Exception {
        long feedId = insertFeed("订阅");
        insertEpisode(feedId, "旧的一期", NOON - 100_000L);
        insertEpisode(feedId, "新的一期", NOON);
        insertEpisode(feedId, "同样时间", NOON);

        List<UnplayedEpisode> unplayed = LiveDataTestSupport.awaitValue(
                repository.observeUnplayedEpisodes());

        assertEquals(3, unplayed.size());
        assertEquals("同样时间", unplayed.get(0).getTitle());
        assertEquals("新的一期", unplayed.get(1).getTitle());
        assertEquals("旧的一期", unplayed.get(2).getTitle());
        assertEquals("订阅", unplayed.get(0).getFeedTitle());
    }

    @Test
    public void completedEpisodesLeaveTheUnplayedList() throws Exception {
        long feedId = insertFeed("订阅");
        long doneId = insertEpisode(feedId, "已听完", NOON);
        insertEpisode(feedId, "还没听", NOON - 1_000L);
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = doneId;
        progress.completed = true;
        database.playbackProgressDao().upsert(progress);

        List<UnplayedEpisode> unplayed = LiveDataTestSupport.awaitValue(
                repository.observeUnplayedEpisodes());

        assertEquals(1, unplayed.size());
        assertEquals("还没听", unplayed.get(0).getTitle());
    }

    @Test
    public void resettingProgressBringsTheEpisodeBackToUnplayed() throws Exception {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "已听完", NOON);
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        progress.completed = true;
        progress.positionMs = 60_000L;
        database.playbackProgressDao().upsert(progress);

        progressRepository.reset(episodeId);

        List<UnplayedEpisode> unplayed = LiveDataTestSupport.awaitValue(
                repository.observeUnplayedEpisodes());
        assertEquals(1, unplayed.size());
        assertEquals("已听完", unplayed.get(0).getTitle());
        assertEquals(0L, unplayed.get(0).getPositionMs());
    }

    @Test
    public void unplayedListExcludesEpisodesOfUnsubscribedFeeds() throws Exception {
        long feedId = insertFeed("订阅");
        long otherFeedId = insertFeed("另一个订阅");
        insertEpisode(feedId, "要删除的", NOON);
        insertEpisode(otherFeedId, "保留的", NOON - 1_000L);

        database.feedDao().deleteById(feedId);

        List<UnplayedEpisode> unplayed = LiveDataTestSupport.awaitValue(
                repository.observeUnplayedEpisodes());
        assertEquals(1, unplayed.size());
        assertEquals("保留的", unplayed.get(0).getTitle());
    }

    // ------------------------------------------------------------ 播放历史

    @Test
    public void historyMergesSessionsPerEpisodeAndSortsByRecent() throws Exception {
        long feedId = insertFeed("订阅");
        long firstId = insertEpisode(feedId, "第 1 期", NOON);
        long secondId = insertEpisode(feedId, "第 2 期", NOON - 1_000L);

        recordSession(firstId, feedId, "订阅", NOON, 30_000L);
        recordSession(firstId, feedId, "订阅", NOON + 60_000L, 10_000L);
        recordSession(secondId, feedId, "订阅", NOON + 30_000L, 20_000L);

        List<PlaybackHistoryItem> history = LiveDataTestSupport.awaitValue(
                repository.observeHistory());

        assertEquals(2, history.size());
        PlaybackHistoryItem first = history.get(0);
        assertEquals("第 1 期", first.getTitle());
        assertEquals(2, first.getSessionCount());
        assertEquals(40_000L, first.getTotalListenedMs());
        assertEquals(NOON + 60_000L, first.getLastListenedAt());
        assertEquals("订阅", first.getFeedTitle());
    }

    @Test
    public void historyHidesEpisodesThatNoLongerExist() throws Exception {
        long feedId = insertFeed("订阅");
        long episodeId = insertEpisode(feedId, "第 1 期", NOON);
        recordSession(episodeId, feedId, "订阅", NOON, 30_000L);

        database.feedDao().deleteById(feedId);

        List<PlaybackHistoryItem> history = LiveDataTestSupport.awaitValue(
                repository.observeHistory());
        assertTrue(history.isEmpty());
        // 累计统计仍然保留。
        assertEquals(30_000L, repository.findSummary().getTotalListenedMs());
    }

    // ------------------------------------------------------------ 辅助

    /** 记录一次收听会话，并按本地日写入聚合。 */
    private void recordSession(long episodeId, long feedId, String feedTitle, long startedAt,
                               long listenedMs) {
        ListeningSession session = new ListeningSession();
        session.episodeId = episodeId;
        session.startedAt = startedAt;
        session.endedAt = startedAt + listenedMs;
        session.listenedMs = listenedMs;
        session.maxPositionMs = listenedMs;
        Map<Long, Long> daily = new HashMap<>();
        daily.put(localTime.startOfDayMillis(startedAt), listenedMs);
        repository.recordSession(session, feedId, feedTitle, daily);
    }

    private long insertFeed(String title) {
        FeedEntity entity = new FeedEntity();
        entity.url = "https://example.com/" + title.hashCode() + ".xml";
        entity.title = title;
        return database.feedDao().insert(entity);
    }

    private long insertEpisode(long feedId, String title, long publishedAt) {
        EpisodeEntity entity = new EpisodeEntity();
        entity.feedId = feedId;
        entity.guid = "guid-" + title + "-" + publishedAt;
        entity.title = title;
        entity.publishedAt = publishedAt;
        entity.addedAt = publishedAt;
        entity.updatedAt = publishedAt;
        return database.episodeDao().insert(entity);
    }

    /** 同步执行的写队列，便于断言写入结果。 */
    private static WriteQueue directQueue() {
        return new WriteQueue() {
            @Override
            public void submit(Runnable task) {
                task.run();
            }

            @Override
            public <T> T submitAndWait(Callable<T> task) throws Exception {
                return task.call();
            }
        };
    }

    /** 构造指定本地时间的时间戳。 */
    private static long localMillis(int year, int month, int day, int hour, int minute, int second) {
        return LocalDateTime.of(year, month, day, hour, minute, second)
                .atZone(ZONE).toInstant().toEpochMilli();
    }
}
