package com.localpodcast.core.common.time;

/**
 * 本地时间抽象：在 {@link Clock} 之上补充"本地日"的概念，供统计按本地时区切日聚合。
 *
 * <p>实现必须保证同一本地日内的 {@link #startOfDayMillis(long)} 结果一致，
 * 且夏令时切换日的前后两日起始时间戳之差可能不等于 24 小时。
 */
public interface LocalTimeProvider extends Clock {

    /**
     * 该时刻所在本地日的起始时间戳（毫秒）。
     *
     * @param epochMillis 时刻（毫秒）
     * @return 本地日 00:00 对应的时间戳
     */
    long startOfDayMillis(long epochMillis);

    /**
     * 该时刻所在本地日的下一天的起始时间戳（毫秒）。
     *
     * @param epochMillis 时刻（毫秒）
     * @return 次日本地 00:00 对应的时间戳
     */
    long nextDayStartMillis(long epochMillis);

    /**
     * 该时刻所在本地日偏移 {@code offsetDays} 天后的本地日起始时间戳（毫秒）。
     *
     * <p>offset 为 0 表示当天，-1 表示前一天，-6 表示近 7 日窗口的最早一天。
     *
     * @param epochMillis 时刻（毫秒）
     * @param offsetDays  偏移天数
     * @return 目标本地日的起始时间戳
     */
    long startOfDayOffsetMillis(long epochMillis, int offsetDays);
}
