package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.time.SystemLocalTimeProvider;
import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;
import com.localpodcast.core.model.repository.StatsRepository;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 收听会话采集器单测：收听时长口径、状态转换、周期落库与本地日切分。
 */
public class ListeningSessionTrackerTest {

    /** 测试使用的固定时区（UTC+8）。 */
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 2026-12-20 12:00:00（UTC+8）对应的时间戳。 */
    private static final long NOON = localMillis(2026, 12, 20, 12, 0, 0);

    /** 常规用例的落库间隔：足够长，避免周期落库干扰断言。 */
    private static final long LONG_FLUSH_INTERVAL_MS = 600_000L;

    private FakeStatsRepository repository;
    private PlaybackFakes.FakeClock clock;
    private ListeningSessionTracker tracker;

    @Before
    public void setUp() {
        clock = new PlaybackFakes.FakeClock(NOON);
        repository = new FakeStatsRepository();
        tracker = newTracker(LONG_FLUSH_INTERVAL_MS);
    }

    private ListeningSessionTracker newTracker(long flushIntervalMs) {
        return new ListeningSessionTracker(clock,
                new SystemLocalTimeProvider(ZONE, clock), Runnable::run, repository, flushIntervalMs);
    }

    // ------------------------------------------------------------ 采集口径

    @Test
    public void playingTimeIsCounted() {
        startEpisode(1L);
        play();

        advance(60_000L, 60);

        assertEquals(60_000L, tracker.getListenedMs());
    }

    @Test
    public void pausedTimeIsNotCounted() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        tracker.onPause();
        long before = tracker.getListenedMs();
        advance(30_000L, 30);

        assertEquals(before, tracker.getListenedMs());
    }

    @Test
    public void bufferingTimeIsNotCountedButTheSessionIsKept() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        tracker.onPlaybackStateChanged(PlayerGateway.STATE_BUFFERING, true);
        advance(30_000L, 30);
        assertEquals(10_000L, tracker.getListenedMs());
        assertTrue(tracker.hasOpenSession());

        tracker.onPlaybackStateChanged(PlayerGateway.STATE_READY, true);
        advance(5_000L, 5);

        assertEquals(15_000L, tracker.getListenedMs());
    }

    @Test
    public void idlePlayerDoesNotCountTime() {
        startEpisode(1L);
        tracker.onPlaybackStateChanged(PlayerGateway.STATE_IDLE, true);

        advance(30_000L, 30);

        assertEquals(0L, tracker.getListenedMs());
    }

    @Test
    public void speedIsNotCompensated() {
        // 采集器只认 wall-clock：倍速播放 60 秒仍然记 60 秒。
        startEpisode(1L);
        play();

        advance(60_000L, 60);

        assertEquals(60_000L, tracker.getListenedMs());
    }

    @Test
    public void maxPositionIsTracked() {
        startEpisode(1L);
        play();

        tracker.onTick(1_000L);
        tracker.onTick(30_000L);
        tracker.onTick(12_000L);

        assertEquals(30_000L, tracker.getMaxPositionMs());
    }

    // ------------------------------------------------------------ 状态转换

    @Test
    public void switchingEpisodesSplitsSessions() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        startEpisode(2L);
        play();
        advance(5_000L, 5);
        tracker.onPause();

        assertEquals(2, repository.records.size());
        assertEquals(1L, repository.records.get(0).session.episodeId);
        assertEquals(2L, repository.records.get(1).session.episodeId);
        assertEquals(10_000L, repository.records.get(0).session.listenedMs);
        assertEquals(5_000L, repository.records.get(1).session.listenedMs);
    }

    @Test
    public void pausingFlushesTheSession() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        tracker.onPause();

        assertEquals(1, repository.records.size());
        assertEquals(10_000L, repository.records.get(0).session.listenedMs);
        assertNotNull(repository.records.get(0).session.endedAt);
        assertFalse(tracker.hasOpenSession());
    }

    @Test
    public void seekingFlushesTheSessionAndStartsANewOne() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        tracker.onSeek(60_000L);

        assertEquals(1, repository.records.size());
        assertEquals(10_000L, repository.records.get(0).session.listenedMs);
        assertTrue(tracker.hasOpenSession());
    }

    @Test
    public void stoppingFlushesTheSession() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        tracker.onStop();

        assertEquals(1, repository.records.size());
        assertEquals(10_000L, repository.records.get(0).session.listenedMs);
        assertFalse(tracker.hasOpenSession());
    }

    @Test
    public void destroyingTheServiceFlushesTheSession() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        tracker.flush();

        assertEquals(1, repository.records.size());
        assertEquals(10_000L, repository.records.get(0).session.listenedMs);
        assertFalse(tracker.hasOpenSession());
    }

    @Test
    public void reconnectingDoesNotCountTheSameTimeTwice() {
        startEpisode(1L);
        play();
        advance(10_000L, 10);

        // 服务重建：会话结束并落库，随后重新开始一个新会话。
        tracker.flush();
        startEpisode(1L);
        play();
        advance(10_000L, 10);
        tracker.flush();

        assertEquals(2, repository.records.size());
        assertEquals(10_000L, repository.records.get(0).session.listenedMs);
        assertEquals(10_000L, repository.records.get(1).session.listenedMs);
        assertTrue(repository.records.get(1).session.startedAt
                > repository.records.get(0).session.startedAt);
    }

    @Test
    public void sessionWithoutListeningTimeIsNotRecorded() {
        startEpisode(1L);
        play();

        tracker.onPause();

        assertTrue(repository.records.isEmpty());
    }

    // ------------------------------------------------------------ 落库

    @Test
    public void sessionIsPersistedAtLeastEveryFiveSeconds() {
        tracker = newTracker(5_000L);
        startEpisode(1L);
        play();

        advance(6_000L, 6);
        assertEquals(1, repository.records.size());
        assertEquals(5_000L, repository.records.get(0).session.listenedMs);

        advance(5_000L, 5);
        assertEquals(2, repository.records.size());
        assertEquals(10_000L, repository.records.get(1).session.listenedMs);

        tracker.onPause();
        assertEquals(3, repository.records.size());
        assertEquals(11_000L, repository.records.get(2).session.listenedMs);
        assertNotNull(repository.records.get(2).session.endedAt);
    }

    @Test
    public void periodicWritesCarryCumulativeValuesAndNonOverlappingDeltas() {
        tracker = newTracker(5_000L);
        startEpisode(1L);
        play();

        advance(6_000L, 6);
        advance(5_000L, 5);
        tracker.onPause();

        assertEquals(3, repository.records.size());
        long total = 0L;
        for (FakeStatsRepository.Record record : repository.records) {
            total += record.dailyTotal();
        }
        assertEquals(11_000L, total);
        assertEquals(5_000L, repository.records.get(0).session.listenedMs);
        assertEquals(10_000L, repository.records.get(1).session.listenedMs);
        assertEquals(11_000L, repository.records.get(2).session.listenedMs);
    }

    @Test
    public void sessionRowCarriesTheExpectedValues() {
        startEpisode(7L);
        play();
        advance(3_000L, 3);
        tracker.onTick(9_000L);

        tracker.onPause();

        ListeningSession session = repository.records.get(0).session;
        assertEquals(7L, session.episodeId);
        assertEquals(NOON, session.startedAt);
        assertEquals(3_000L, session.listenedMs);
        assertEquals(9_000L, session.maxPositionMs);
        assertEquals(Long.valueOf(NOON + 3_000L), session.endedAt);
        assertEquals(10L, repository.records.get(0).feedId);
        assertEquals("订阅", repository.records.get(0).feedTitle);
    }

    @Test
    public void dailyAggregationIsSplitAtLocalMidnight() {
        // 23:59:59 开始播放，跨过零点后继续。
        clock = new PlaybackFakes.FakeClock(localMillis(2026, 12, 20, 23, 59, 59));
        tracker = newTracker(LONG_FLUSH_INTERVAL_MS);

        tracker.onEpisodeChanged(1L, 10L, "订阅");
        tracker.onPlaybackStateChanged(PlayerGateway.STATE_READY, true);
        advance(3_000L, 3);
        tracker.onPause();

        assertEquals(1, repository.records.size());
        Map<Long, Long> daily = repository.records.get(0).daily;
        assertEquals(2, daily.size());
        long firstDay = localMillis(2026, 12, 20, 0, 0, 0);
        long secondDay = localMillis(2026, 12, 21, 0, 0, 0);
        // 零点前 1 秒归入前一天，零点后 2 秒归入后一天。
        assertEquals(Long.valueOf(1_000L), daily.get(firstDay));
        assertEquals(Long.valueOf(2_000L), daily.get(secondDay));
    }

    // ------------------------------------------------------------ 辅助

    private void startEpisode(long episodeId) {
        tracker.onEpisodeChanged(episodeId, 10L, "订阅");
    }

    private void play() {
        tracker.onPlaybackStateChanged(PlayerGateway.STATE_READY, true);
    }

    /** 推进时钟并按固定步长触发周期回调。 */
    private void advance(long totalMs, int ticks) {
        long step = totalMs / Math.max(1, ticks);
        long position = 0L;
        for (int i = 0; i < ticks; i++) {
            clock.advance(step);
            position += step;
            tracker.onTick(position);
        }
    }

    /** 构造指定本地时间的时间戳。 */
    private static long localMillis(int year, int month, int day, int hour, int minute, int second) {
        return LocalDateTime.of(year, month, day, hour, minute, second)
                .atZone(ZONE).toInstant().toEpochMilli();
    }

    /** 记录落库调用的统计仓库替身。 */
    static final class FakeStatsRepository implements StatsRepository {

        /** 一次落库调用。 */
        static final class Record {
            final ListeningSession session;
            final long feedId;
            final String feedTitle;
            final Map<Long, Long> daily;

            Record(ListeningSession session, long feedId, String feedTitle, Map<Long, Long> daily) {
                this.session = session;
                this.feedId = feedId;
                this.feedTitle = feedTitle;
                this.daily = daily == null ? Collections.emptyMap() : daily;
            }

            long dailyTotal() {
                long total = 0L;
                for (Long value : daily.values()) {
                    total += value;
                }
                return total;
            }
        }

        final List<Record> records = new ArrayList<>();

        @Override
        public void recordSession(ListeningSession session, long feedId, String feedTitle,
                                  Map<Long, Long> dailyListenedMs) {
            records.add(new Record(session, feedId, feedTitle, dailyListenedMs));
        }

        @Override
        public LiveData<StatsSummary> observeSummary() {
            return new MutableLiveData<>(StatsSummary.empty());
        }

        @Override
        public LiveData<List<FeedListeningStat>> observeFeedRanking() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public LiveData<List<UnplayedEpisode>> observeUnplayedEpisodes() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public LiveData<List<PlaybackHistoryItem>> observeHistory() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public StatsSummary findSummary() {
            return StatsSummary.empty();
        }

        @Override
        public void clearHistory() {
            records.clear();
        }

        @Override
        public void refreshWindow() {
            // 测试替身无需处理
        }
    }
}
