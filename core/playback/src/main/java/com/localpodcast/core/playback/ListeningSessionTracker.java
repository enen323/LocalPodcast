package com.localpodcast.core.playback;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.repository.StatsRepository;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 收听会话采集器：只在"正在播放且播放器就绪"时累计真实 wall-clock 时间。
 *
 * <p>口径（统计验收项）：
 * <ul>
 *   <li>暂停、缓冲不计；后台播放与锁屏播放照常计入（由播放服务持有的状态机驱动，
 *       不依赖 Activity 生命周期）；</li>
 *   <li>倍速不折算：2x 播放 60 秒记 60 秒；</li>
 *   <li>连续收听同一剧集是一个会话；切换剧集、暂停、跳转、停止、服务销毁与
 *       划掉任务都会结束并落库当前会话；</li>
 *   <li>缓冲期间保持同一会话但不累计时间；</li>
 *   <li>播放中按固定间隔落库，进程被杀最多丢失极小尾差。</li>
 * </ul>
 *
 * <p>时钟与本地时区均可注入，因此状态转换可以用固定时钟逐条断言。
 */
public final class ListeningSessionTracker {

    /** 落库间隔：5 秒。 */
    public static final long DEFAULT_FLUSH_INTERVAL_MS = 5000L;

    private final Clock clock;
    private final LocalTimeProvider localTime;
    private final TaskRunner writer;
    private final StatsRepository repository;
    private final long flushIntervalMs;

    /** 当前会话所属剧集。 */
    private long episodeId;

    /** 当前会话所属订阅 id（写入时快照）。 */
    private long feedId;

    /** 当前会话所属订阅标题（写入时快照）。 */
    private String feedTitle;

    /** 会话是否处于打开状态。 */
    private boolean sessionOpen;

    /** 会话开始时间戳（毫秒）。 */
    private long startedAt;

    /** 会话内累计收听时长（毫秒）。 */
    private long listenedMs;

    /** 已经落库的收听时长（毫秒），用于计算增量。 */
    private long persistedListenedMs;

    /** 会话内到达过的最大播放位置（毫秒）。 */
    private long maxPositionMs;

    /** 上次落库时间戳（毫秒）。 */
    private long lastPersistAt;

    /** 已产生但尚未落库的按本地日收听时长。 */
    private final Map<Long, Long> pendingDaily = new LinkedHashMap<>();

    /** 播放器状态，取值与 {@link PlayerGateway#STATE_*} 一致。 */
    private int playerState = PlayerGateway.STATE_IDLE;

    /** 播放器是否处于播放中。 */
    private boolean playing;

    /** 当前是否在累计收听时长。 */
    private boolean counting;

    /** 上次累计的时间点（毫秒）。 */
    private long lastTickAt;

    /** 会话开始时间的单调守卫，保证同一剧集的两次会话不会撞上同一毫秒。 */
    private long lastStartedAt;

    public ListeningSessionTracker(Clock clock, LocalTimeProvider localTime, TaskRunner writer,
                                   StatsRepository repository) {
        this(clock, localTime, writer, repository, DEFAULT_FLUSH_INTERVAL_MS);
    }

    public ListeningSessionTracker(Clock clock, LocalTimeProvider localTime, TaskRunner writer,
                                   StatsRepository repository, long flushIntervalMs) {
        this.clock = clock;
        this.localTime = localTime;
        this.writer = writer;
        this.repository = repository;
        this.flushIntervalMs = flushIntervalMs;
    }

    // ------------------------------------------------------------ 状态事件

    /**
     * 切换到新的剧集：结束并落库当前会话，随后按新剧集重新计时。
     *
     * @param episodeId 新剧集 id
     * @param feedId    新剧集所属订阅 id
     * @param feedTitle 新剧集所属订阅标题
     */
    public void onEpisodeChanged(long episodeId, long feedId, String feedTitle) {
        closeSession();
        this.episodeId = episodeId;
        this.feedId = feedId;
        this.feedTitle = feedTitle;
        // 新媒体尚未开始播放，先按"未播放"处理，等播放器就绪后再开始计时。
        this.playing = false;
        syncState();
    }

    /**
     * 播放器状态变化。
     *
     * @param playerState 播放器状态，取值与 {@link PlayerGateway#STATE_*} 一致
     * @param isPlaying   是否正在播放
     */
    public void onPlaybackStateChanged(int playerState, boolean isPlaying) {
        this.playerState = playerState;
        this.playing = isPlaying;
        if (!isPlaying && playerState != PlayerGateway.STATE_BUFFERING) {
            // 暂停 / 结束 / 空闲：结束当前会话；缓冲则保持会话但不计时。
            closeSession();
        }
        syncState();
    }

    /**
     * 周期调用：累计收听时长、更新最大播放位置，并在到期时落库。
     *
     * @param positionMs 当前播放位置（毫秒）
     */
    public void onTick(long positionMs) {
        updateMaxPosition(positionMs);
        if (counting) {
            long now = clock.nowMillis();
            addListening(lastTickAt, now);
            lastTickAt = now;
        }
        maybePersist();
    }

    /**
     * 跳转：结束当前会话并落库；仍在播放时随即开始新的会话。
     *
     * @param positionMs 跳转后的播放位置（毫秒）
     */
    public void onSeek(long positionMs) {
        updateMaxPosition(positionMs);
        closeSession();
        syncState();
    }

    /** 暂停播放：结束并落库当前会话。 */
    public void onPause() {
        this.playing = false;
        closeSession();
        syncState();
    }

    /** 恢复播放：仍在就绪状态时开始新的会话。 */
    public void onResume() {
        this.playing = true;
        syncState();
    }

    /** 停止播放：结束并落库当前会话。 */
    public void onStop() {
        this.playing = false;
        this.playerState = PlayerGateway.STATE_IDLE;
        closeSession();
        syncState();
    }

    /** 结束并落库当前会话（服务销毁、划掉任务时调用）。 */
    public void flush() {
        closeSession();
    }

    // ------------------------------------------------------------ 查询

    /** 当前会话是否处于打开状态。 */
    public boolean hasOpenSession() {
        return sessionOpen;
    }

    /** 当前会话累计的收听时长（毫秒）。 */
    public long getListenedMs() {
        return listenedMs;
    }

    /** 当前会话到达过的最大播放位置（毫秒）。 */
    public long getMaxPositionMs() {
        return maxPositionMs;
    }

    // ------------------------------------------------------------ 内部实现

    /** 依据播放器状态同步计时状态。 */
    private void syncState() {
        boolean shouldCount = playing && playerState == PlayerGateway.STATE_READY;
        if (shouldCount) {
            if (!sessionOpen) {
                openSession();
            }
            if (!counting) {
                counting = true;
                lastTickAt = clock.nowMillis();
            }
            return;
        }
        if (counting) {
            addListening(lastTickAt, clock.nowMillis());
            counting = false;
        }
    }

    /** 开启新会话。 */
    private void openSession() {
        sessionOpen = true;
        long now = clock.nowMillis();
        // 保证同一剧集的两次会话不会落在同一毫秒，便于按 (剧集, 开始时间) 定位会话行。
        startedAt = Math.max(now, lastStartedAt + 1L);
        lastStartedAt = startedAt;
        listenedMs = 0L;
        persistedListenedMs = 0L;
        maxPositionMs = 0L;
        lastPersistAt = now;
        pendingDaily.clear();
    }

    /** 结束并落库当前会话。 */
    private void closeSession() {
        if (!sessionOpen) {
            return;
        }
        if (counting) {
            addListening(lastTickAt, clock.nowMillis());
            counting = false;
        }
        sessionOpen = false;
        persist(true);
    }

    /** 累计一段实际收听时间，并按本地日拆分归属。 */
    private void addListening(long from, long to) {
        if (to <= from) {
            return;
        }
        long cursor = from;
        while (cursor < to) {
            long dayEnd = localTime.nextDayStartMillis(cursor);
            if (dayEnd <= cursor) {
                dayEnd = cursor + 1L;
            }
            long segmentEnd = Math.min(to, dayEnd);
            long dayStart = localTime.startOfDayMillis(cursor);
            Long current = pendingDaily.get(dayStart);
            pendingDaily.put(dayStart, (current == null ? 0L : current) + (segmentEnd - cursor));
            cursor = segmentEnd;
        }
        listenedMs += (to - from);
    }

    /** 更新会话内到达过的最大播放位置。 */
    private void updateMaxPosition(long positionMs) {
        if (positionMs > maxPositionMs) {
            maxPositionMs = positionMs;
        }
    }

    /** 到达落库间隔时落库当前会话。 */
    private void maybePersist() {
        if (!sessionOpen) {
            return;
        }
        if (listenedMs <= persistedListenedMs) {
            return;
        }
        if (clock.nowMillis() - lastPersistAt < flushIntervalMs) {
            return;
        }
        persist(false);
    }

    /**
     * 落库当前会话。
     *
     * @param closing true 表示会话结束（写入结束时间），false 表示进行中的周期落库
     */
    private void persist(boolean closing) {
        if (repository == null) {
            return;
        }
        if (listenedMs <= 0L) {
            // 没有实际收听时间，不产生会话记录。
            pendingDaily.clear();
            persistedListenedMs = listenedMs;
            return;
        }
        if (!closing && listenedMs <= persistedListenedMs) {
            return;
        }
        final Map<Long, Long> delta = new LinkedHashMap<>(pendingDaily);
        pendingDaily.clear();
        persistedListenedMs = listenedMs;
        lastPersistAt = clock.nowMillis();

        final ListeningSession session = new ListeningSession();
        session.episodeId = episodeId;
        session.startedAt = startedAt;
        session.endedAt = closing ? Long.valueOf(clock.nowMillis()) : null;
        session.listenedMs = listenedMs;
        session.maxPositionMs = maxPositionMs;
        final long snapshotFeedId = feedId;
        final String snapshotFeedTitle = feedTitle;
        writer.execute(() -> repository.recordSession(session, snapshotFeedId, snapshotFeedTitle, delta));
    }
}
