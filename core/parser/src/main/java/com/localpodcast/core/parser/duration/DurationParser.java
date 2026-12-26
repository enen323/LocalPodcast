package com.localpodcast.core.parser.duration;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code itunes:duration} 时长解析。
 *
 * <p>支持 {@code HH:MM:SS}、{@code MM:SS}、纯秒数（含小数）与 ISO-8601（{@code PT1H2M3S}），
 * 统一换算为毫秒；非法或空值返回 null，不抛异常。
 */
public final class DurationParser {

    private static final Pattern COLON_FORM = Pattern.compile("^(\\d+):(\\d{1,2}):(\\d{1,2})$");
    private static final Pattern SHORT_FORM = Pattern.compile("^(\\d{1,3}):(\\d{1,2})$");
    private static final Pattern SECONDS_FORM = Pattern.compile("^(\\d+(?:\\.\\d+)?)$");
    private static final Pattern ISO_FORM = Pattern.compile(
            "^P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+(?:\\.\\d+)?)S)?)?$",
            Pattern.CASE_INSENSITIVE);

    private DurationParser() {
    }

    /**
     * 解析时长文本。
     *
     * @param raw 时长文本，可为 null
     * @return 时长毫秒；无法解析时为 null
     */
    public static Long parseDurationMs(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }

        Matcher iso = ISO_FORM.matcher(value);
        if (iso.matches()) {
            return parseIso(iso);
        }

        Matcher colon = COLON_FORM.matcher(value);
        if (colon.matches()) {
            long hours = Long.parseLong(colon.group(1));
            long minutes = Long.parseLong(colon.group(2));
            long seconds = Long.parseLong(colon.group(3));
            if (minutes > 59 || seconds > 59) {
                return null;
            }
            return ((hours * 60L + minutes) * 60L + seconds) * 1000L;
        }

        Matcher shortForm = SHORT_FORM.matcher(value);
        if (shortForm.matches()) {
            long minutes = Long.parseLong(shortForm.group(1));
            long seconds = Long.parseLong(shortForm.group(2));
            if (seconds > 59) {
                return null;
            }
            return (minutes * 60L + seconds) * 1000L;
        }

        Matcher seconds = SECONDS_FORM.matcher(value);
        if (seconds.matches()) {
            return Math.round(Double.parseDouble(seconds.group(1)) * 1000d);
        }

        return null;
    }

    private static Long parseIso(Matcher matcher) {
        long days = group(matcher, 1);
        long hours = group(matcher, 2);
        long minutes = group(matcher, 3);
        double seconds = matcher.group(4) == null ? 0d : Double.parseDouble(matcher.group(4));
        if (days == 0 && hours == 0 && minutes == 0 && seconds == 0d) {
            return 0L;
        }
        double totalMs = ((days * 24L + hours) * 60L + minutes) * 60_000d + seconds * 1000d;
        return Math.round(totalMs);
    }

    private static long group(Matcher matcher, int index) {
        String value = matcher.group(index);
        return value == null ? 0L : Long.parseLong(value);
    }
}
