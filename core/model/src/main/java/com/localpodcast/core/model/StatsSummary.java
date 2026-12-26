package com.localpodcast.core.model;

/**
 * 统计概览：今日、近 7 日与累计收听时长，以及已听剧集数。
 *
 * <p>时长口径为实际收听的 wall-clock 毫秒（不含暂停与缓冲，不按倍速折算）。
 */
public final class StatsSummary {

    private final long todayListenedMs;
    private final long last7DaysListenedMs;
    private final long totalListenedMs;
    private final int listenedEpisodeCount;

    public StatsSummary(long todayListenedMs, long last7DaysListenedMs, long totalListenedMs,
                         int listenedEpisodeCount) {
        this.todayListenedMs = Math.max(0L, todayListenedMs);
        this.last7DaysListenedMs = Math.max(0L, last7DaysListenedMs);
        this.totalListenedMs = Math.max(0L, totalListenedMs);
        this.listenedEpisodeCount = Math.max(0, listenedEpisodeCount);
    }

    /** 空统计：各项均为 0。 */
    public static StatsSummary empty() {
        return new StatsSummary(0L, 0L, 0L, 0);
    }

    /** 今日收听时长（毫秒）。 */
    public long getTodayListenedMs() {
        return todayListenedMs;
    }

    /** 近 7 日（含今日）收听时长（毫秒）。 */
    public long getLast7DaysListenedMs() {
        return last7DaysListenedMs;
    }

    /** 累计收听时长（毫秒）。 */
    public long getTotalListenedMs() {
        return totalListenedMs;
    }

    /** 已听（已完成）剧集数。 */
    public int getListenedEpisodeCount() {
        return listenedEpisodeCount;
    }
}
