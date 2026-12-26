package com.localpodcast.core.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.localpodcast.core.parser.date.DateParser;

import org.junit.Test;

import java.time.Instant;

/**
 * 发布日期解析单测：RFC 822 与 ISO 8601 统一换算为 UTC 时间戳，显式时区正确换算。
 */
public class DateParserTest {

    @Test
    public void parsesRfc822WithGmt() {
        Long expected = Instant.parse("2008-06-03T11:05:30Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("Tue, 03 Jun 2008 11:05:30 GMT"));
    }

    @Test
    public void parsesRfc822WithoutWeekday() {
        Long expected = Instant.parse("2008-06-03T11:05:30Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("03 Jun 2008 11:05:30 GMT"));
    }

    @Test
    public void parsesRfc822WithNumericOffset() {
        Long expected = Instant.parse("2008-06-03T03:05:30Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("Tue, 03 Jun 2008 11:05:30 +0800"));
    }

    @Test
    public void parsesRfc822WithNegativeOffset() {
        Long expected = Instant.parse("2008-06-03T16:05:30Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("Tue, 03 Jun 2008 11:05:30 -0500"));
    }

    @Test
    public void parsesRfc822WithZoneAbbreviation() {
        Long expected = Instant.parse("2008-06-03T16:05:30Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("Tue, 03 Jun 2008 11:05:30 EST"));
    }

    @Test
    public void parsesRfc822WithoutSeconds() {
        Long expected = Instant.parse("2008-06-03T11:05:00Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("Tue, 03 Jun 2008 11:05 GMT"));
    }

    @Test
    public void parsesIso8601WithZulu() {
        Long expected = Instant.parse("2024-01-02T03:04:05Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("2024-01-02T03:04:05Z"));
    }

    @Test
    public void parsesIso8601WithOffset() {
        Long expected = Instant.parse("2024-01-02T01:04:05Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("2024-01-02T03:04:05+02:00"));
    }

    @Test
    public void parsesIso8601WithMilliseconds() {
        Long expected = Instant.parse("2024-01-02T03:04:05.250Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("2024-01-02T03:04:05.250Z"));
    }

    @Test
    public void parsesIso8601DateOnly() {
        Long expected = Instant.parse("2024-01-02T00:00:00Z").toEpochMilli();
        assertEquals(expected, DateParser.parseDate("2024-01-02"));
    }

    @Test
    public void returnsNullForIllegalDate() {
        assertNull(DateParser.parseDate("昨天"));
    }

    @Test
    public void returnsNullForEmptyDate() {
        assertNull(DateParser.parseDate("   "));
    }
}
