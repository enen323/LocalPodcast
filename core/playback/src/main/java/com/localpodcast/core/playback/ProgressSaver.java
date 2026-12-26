package com.localpodcast.core.playback;

import com.localpodcast.core.common.time.Clock;

/**
 * 播放进度节流保存器。
 *
 * <p>播放期间按固定间隔落库；暂停、跳转、停止等关键事件通过
 * {@link #markSaved()} 之后的强制保存路径立即写库。时钟可注入，便于单测。
 */
public final class ProgressSaver {

    /** 落库间隔：5 秒。 */
    public static final long DEFAULT_INTERVAL_MS = 5000L;

    private final Clock clock;
    private final long intervalMs;
    private boolean saved;
    private long lastSavedAtMs;
    private long positionMs;
    private long durationMs;

    public ProgressSaver(Clock clock) {
        this(clock, DEFAULT_INTERVAL_MS);
    }

    public ProgressSaver(Clock clock, long intervalMs) {
        this.clock = clock;
        this.intervalMs = intervalMs;
    }

    /** 记录当前播放位置与时长。 */
    public void record(long positionMs, long durationMs) {
        this.positionMs = Math.max(0L, positionMs);
        this.durationMs = Math.max(0L, durationMs);
    }

    /** 是否到了落库时间。 */
    public boolean isDue() {
        if (!saved) {
            return true;
        }
        return clock.nowMillis() - lastSavedAtMs >= intervalMs;
    }

    /** 标记已落库，重置节流窗口。 */
    public void markSaved() {
        this.saved = true;
        this.lastSavedAtMs = clock.nowMillis();
    }

    /** 上次记录的播放位置。 */
    public long getPositionMs() {
        return positionMs;
    }

    /** 上次记录的媒体时长。 */
    public long getDurationMs() {
        return durationMs;
    }

    /** 落库间隔（毫秒）。 */
    public long getIntervalMs() {
        return intervalMs;
    }
}
