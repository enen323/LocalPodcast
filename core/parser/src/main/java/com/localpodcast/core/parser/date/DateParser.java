package com.localpodcast.core.parser.date;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 发布日期解析：RFC 822（RFC 2822）与 ISO 8601 统一转换为 UTC 时间戳（毫秒）。
 *
 * <p>带显式时区的时间会正确换算；不带时区时按 UTC 处理，保证结果可复现。
 */
public final class DateParser {

    private static final Pattern RFC822 = Pattern.compile(
            "^(?:[A-Za-z]{3,},?\\s+)?(\\d{1,2})\\s+([A-Za-z]{3})\\s+(\\d{2,4})"
                    + "\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*(.*)$");

    private static final Map<String, Integer> MONTHS = new HashMap<>();
    private static final Map<String, Integer> ZONE_OFFSETS = new HashMap<>();

    static {
        String[] months = {"jan", "feb", "mar", "apr", "may", "jun",
                "jul", "aug", "sep", "oct", "nov", "dec"};
        for (int i = 0; i < months.length; i++) {
            MONTHS.put(months[i], i + 1);
        }
        ZONE_OFFSETS.put("gmt", 0);
        ZONE_OFFSETS.put("ut", 0);
        ZONE_OFFSETS.put("utc", 0);
        ZONE_OFFSETS.put("z", 0);
        ZONE_OFFSETS.put("est", -5 * 60);
        ZONE_OFFSETS.put("edt", -4 * 60);
        ZONE_OFFSETS.put("cst", -6 * 60);
        ZONE_OFFSETS.put("cdt", -5 * 60);
        ZONE_OFFSETS.put("mst", -7 * 60);
        ZONE_OFFSETS.put("mdt", -6 * 60);
        ZONE_OFFSETS.put("pst", -8 * 60);
        ZONE_OFFSETS.put("pdt", -7 * 60);
    }

    private DateParser() {
    }

    /**
     * 解析日期文本。
     *
     * @param raw 日期文本，可为 null
     * @return UTC 时间戳（毫秒）；无法解析时为 null
     */
    public static Long parseDate(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        Long iso = parseIso8601(value);
        if (iso != null) {
            return iso;
        }
        return parseRfc822(value);
    }

    private static Long parseIso8601(String value) {
        try {
            return OffsetDateTime.parse(value, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    .toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 继续尝试其它格式
        }
        try {
            return ZonedDateTime.parse(value, DateTimeFormatter.ISO_ZONED_DATE_TIME)
                    .toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 继续尝试其它格式
        }
        try {
            return java.time.Instant.parse(value).toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 继续尝试其它格式
        }
        try {
            return LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    .toInstant(ZoneOffset.UTC).toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // 继续尝试其它格式
        }
        try {
            return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE)
                    .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static Long parseRfc822(String value) {
        Matcher matcher = RFC822.matcher(value);
        if (!matcher.matches()) {
            return null;
        }
        int day = Integer.parseInt(matcher.group(1));
        String monthName = matcher.group(2).toLowerCase(Locale.ROOT);
        Integer month = MONTHS.get(monthName);
        if (month == null) {
            return null;
        }
        int year = Integer.parseInt(matcher.group(3));
        if (year < 100) {
            year += year < 70 ? 2000 : 1900;
        }
        int hour = Integer.parseInt(matcher.group(4));
        int minute = Integer.parseInt(matcher.group(5));
        int second = matcher.group(6) == null ? 0 : Integer.parseInt(matcher.group(6));
        if (hour > 23 || minute > 59 || second > 60) {
            return null;
        }
        ZoneOffset offset = parseOffset(matcher.group(7));
        LocalDateTime local = LocalDateTime.of(year, month, day, hour, minute, Math.min(second, 59));
        return local.toInstant(offset).toEpochMilli();
    }

    /**
     * 解析 RFC 822 时区：支持 {@code +0800} / {@code -0500} 数字偏移与常见英文缩写。
     */
    private static ZoneOffset parseOffset(String rawZone) {
        String zone = rawZone == null ? "" : rawZone.trim();
        if (zone.isEmpty()) {
            return ZoneOffset.UTC;
        }
        Matcher numeric = Pattern.compile("^([+-])(\\d{2})(\\d{2})$").matcher(zone);
        if (numeric.matches()) {
            int sign = "-".equals(numeric.group(1)) ? -1 : 1;
            int hours = Integer.parseInt(numeric.group(2));
            int minutes = Integer.parseInt(numeric.group(3));
            int totalMinutes = sign * (hours * 60 + minutes);
            return ZoneOffset.ofTotalSeconds(totalMinutes * 60);
        }
        Integer minutes = ZONE_OFFSETS.get(zone.toLowerCase(Locale.ROOT));
        if (minutes == null) {
            return ZoneOffset.UTC;
        }
        return ZoneOffset.ofTotalSeconds(minutes * 60);
    }
}
