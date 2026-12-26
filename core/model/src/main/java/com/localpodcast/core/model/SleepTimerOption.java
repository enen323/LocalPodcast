package com.localpodcast.core.model;

/**
 * 睡眠定时选项。
 *
 * <p>到点执行 {@code pause()}（而非 stop），保留播放进度并自动清除定时器。
 */
public enum SleepTimerOption {

    /** 关闭。 */
    OFF(0L),

    /** 15 分钟后。 */
    MINUTES_15(15L * 60L * 1000L),

    /** 30 分钟后。 */
    MINUTES_30(30L * 60L * 1000L),

    /** 45 分钟后。 */
    MINUTES_45(45L * 60L * 1000L),

    /** 60 分钟后。 */
    MINUTES_60(60L * 60L * 1000L),

    /** 本集播放结束时。 */
    END_OF_EPISODE(-1L);

    private final long durationMs;

    SleepTimerOption(long durationMs) {
        this.durationMs = durationMs;
    }

    /**
     * 定时时长（毫秒）；{@link #OFF} 为 0，{@link #END_OF_EPISODE} 为 -1。
     */
    public long getDurationMs() {
        return durationMs;
    }

    /** 是否为固定时长定时。 */
    public boolean isTimed() {
        return durationMs > 0L;
    }

    /** 是否在播放结束时触发。 */
    public boolean isEndOfEpisode() {
        return this == END_OF_EPISODE;
    }

    /**
     * 按分钟数解析定时选项；无法匹配时返回 {@link #OFF}。
     */
    public static SleepTimerOption fromMinutes(int minutes) {
        for (SleepTimerOption option : values()) {
            if (option.isTimed() && option.durationMs == minutes * 60L * 1000L) {
                return option;
            }
        }
        return OFF;
    }
}
