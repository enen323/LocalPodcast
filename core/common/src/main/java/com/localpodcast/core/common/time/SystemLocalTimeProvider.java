package com.localpodcast.core.common.time;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * 基于系统时区与可注入时钟的本地时间实现。
 *
 * <p>时区与时钟都可以注入，因此"本地日"的边界可以在测试中固定下来，
 * 跨零点的统计口径也能被逐条断言。
 */
public final class SystemLocalTimeProvider implements LocalTimeProvider {

    private final ZoneId zoneId;
    private final Clock clock;

    /** 使用设备当前时区与系统时钟。 */
    public SystemLocalTimeProvider() {
        this(ZoneId.systemDefault(), new SystemClock());
    }

    /**
     * @param zoneId 使用的时区
     */
    public SystemLocalTimeProvider(ZoneId zoneId) {
        this(zoneId, new SystemClock());
    }

    /**
     * @param zoneId 使用的时区
     * @param clock  时钟
     */
    public SystemLocalTimeProvider(ZoneId zoneId, Clock clock) {
        this.zoneId = zoneId == null ? ZoneId.systemDefault() : zoneId;
        this.clock = clock == null ? new SystemClock() : clock;
    }

    @Override
    public long nowMillis() {
        return clock.nowMillis();
    }

    @Override
    public long startOfDayMillis(long epochMillis) {
        return dateOf(epochMillis).atStartOfDay(zoneId).toInstant().toEpochMilli();
    }

    @Override
    public long nextDayStartMillis(long epochMillis) {
        return dateOf(epochMillis).plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli();
    }

    @Override
    public long startOfDayOffsetMillis(long epochMillis, int offsetDays) {
        return dateOf(epochMillis).plusDays(offsetDays).atStartOfDay(zoneId).toInstant().toEpochMilli();
    }

    /** 该时刻所在本地日。 */
    private LocalDate dateOf(long epochMillis) {
        ZonedDateTime moment = Instant.ofEpochMilli(epochMillis).atZone(zoneId);
        return moment.toLocalDate();
    }
}
