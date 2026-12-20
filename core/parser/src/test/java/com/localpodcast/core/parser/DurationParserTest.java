package com.localpodcast.core.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.localpodcast.core.parser.duration.DurationParser;

import org.junit.Test;

/**
 * 时长解析单测：覆盖 {@code HH:MM:SS}、{@code MM:SS}、纯秒数与 ISO-8601 格式，以及非法值。
 */
public class DurationParserTest {

    @Test
    public void parsesHoursMinutesSeconds() {
        assertEquals(Long.valueOf(3723000L), DurationParser.parseDurationMs("01:02:03"));
    }

    @Test
    public void parsesZeroPaddedHours() {
        assertEquals(Long.valueOf(3_600_000L), DurationParser.parseDurationMs("01:00:00"));
    }

    @Test
    public void parsesMinutesAndSeconds() {
        assertEquals(Long.valueOf(125_000L), DurationParser.parseDurationMs("02:05"));
    }

    @Test
    public void parsesPlainSeconds() {
        assertEquals(Long.valueOf(90_000L), DurationParser.parseDurationMs("90"));
    }

    @Test
    public void parsesFractionalSeconds() {
        assertEquals(Long.valueOf(1500L), DurationParser.parseDurationMs("1.5"));
    }

    @Test
    public void parsesIso8601Duration() {
        assertEquals(Long.valueOf(3_723_000L), DurationParser.parseDurationMs("PT1H2M3S"));
    }

    @Test
    public void parsesIso8601DurationWithOnlyHours() {
        assertEquals(Long.valueOf(7_200_000L), DurationParser.parseDurationMs("PT2H"));
    }

    @Test
    public void parsesIso8601DurationWithMinutesAndSeconds() {
        assertEquals(Long.valueOf(90_000L), DurationParser.parseDurationMs("PT1M30S"));
    }

    @Test
    public void returnsNullForEmptyValue() {
        assertNull(DurationParser.parseDurationMs(""));
    }

    @Test
    public void returnsNullForNullValue() {
        assertNull(DurationParser.parseDurationMs(null));
    }

    @Test
    public void returnsNullForIllegalValue() {
        assertNull(DurationParser.parseDurationMs("约半小时"));
    }

    @Test
    public void returnsNullForOutOfRangeMinutes() {
        assertNull(DurationParser.parseDurationMs("01:99:00"));
    }
}
