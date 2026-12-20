package com.localpodcast.core.parser.subtitle;

import com.localpodcast.core.model.SubtitleCue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 侧车字幕解析器：支持 SRT 与 VTT。
 *
 * <p>时间轴统一解析为毫秒。畸形条目（时间行无法解析、结束早于开始、无文本）被跳过，
 * 不会导致整体解析失败。解析结果按起始时间升序排列。
 */
public final class SubtitleParser {

    private SubtitleParser() {
    }

    /**
     * 按指定格式解析字幕内容。
     *
     * @param content 字幕文本
     * @param format  字幕格式；为 null 时按内容嗅探
     * @return 字幕条目列表；无法解析时返回空列表
     */
    public static List<SubtitleCue> parse(String content, SubtitleFormat format) {
        if (content == null || content.trim().isEmpty()) {
            return Collections.emptyList();
        }
        SubtitleFormat effective = format == null ? detect(content) : format;
        if (effective == null) {
            return Collections.emptyList();
        }
        List<SubtitleCue> cues = effective == SubtitleFormat.VTT ? parseVtt(content) : parseSrt(content);
        return cues;
    }

    /**
     * 解析 SRT 字幕。
     */
    public static List<SubtitleCue> parseSrt(String content) {
        return parseInternal(content, false);
    }

    /**
     * 解析 VTT 字幕。
     */
    public static List<SubtitleCue> parseVtt(String content) {
        return parseInternal(content, true);
    }

    /**
     * 内容嗅探：出现 {@code WEBVTT} 头判为 VTT，否则判为 SRT。
     */
    public static SubtitleFormat detect(String content) {
        if (content == null) {
            return null;
        }
        String head = content.length() > 512 ? content.substring(0, 512) : content;
        if (head.toUpperCase().startsWith("WEBVTT")) {
            return SubtitleFormat.VTT;
        }
        if (head.contains("-->")) {
            return SubtitleFormat.SRT;
        }
        return null;
    }

    private static List<SubtitleCue> parseInternal(String content, boolean vtt) {
        List<SubtitleCue> cues = new ArrayList<>();
        if (content == null) {
            return cues;
        }
        String normalized = content.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);

        long startMs = -1L;
        long endMs = -1L;
        boolean inCue = false;
        boolean inNote = false;
        StringBuilder text = new StringBuilder();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i] == null ? "" : lines[i].trim();
            if (line.isEmpty()) {
                if (inCue) {
                    addCue(cues, startMs, endMs, text.toString());
                    inCue = false;
                    text.setLength(0);
                }
                inNote = false;
                continue;
            }
            if (inNote) {
                continue;
            }
            if (vtt && line.toUpperCase().startsWith("WEBVTT")) {
                continue;
            }
            if (vtt && (line.toUpperCase().startsWith("NOTE")
                    || line.toUpperCase().startsWith("STYLE")
                    || line.toUpperCase().startsWith("REGION"))) {
                if (inCue) {
                    addCue(cues, startMs, endMs, text.toString());
                    inCue = false;
                    text.setLength(0);
                }
                inNote = line.toUpperCase().startsWith("NOTE");
                continue;
            }

            int arrow = line.indexOf("-->");
            if (arrow >= 0) {
                if (inCue) {
                    addCue(cues, startMs, endMs, text.toString());
                    text.setLength(0);
                }
                String left = line.substring(0, arrow).trim();
                String right = line.substring(arrow + 3).trim();
                String[] rightParts = right.split("\\s+");
                long parsedStart = parseTimestamp(left);
                long parsedEnd = rightParts.length > 0 ? parseTimestamp(rightParts[0]) : -1L;
                if (parsedStart >= 0L && parsedEnd >= parsedStart) {
                    startMs = parsedStart;
                    endMs = parsedEnd;
                    inCue = true;
                } else {
                    inCue = false;
                }
                continue;
            }

            if (!inCue) {
                // 序号行或 cue id 行，忽略。
                continue;
            }
            // SRT 序号行后紧跟时间行（条目间缺少空行）时视为新条目开始。
            if (isDigits(line) && i + 1 < lines.length && lines[i + 1] != null
                    && lines[i + 1].contains("-->")) {
                addCue(cues, startMs, endMs, text.toString());
                inCue = false;
                text.setLength(0);
                continue;
            }
            if (text.length() > 0) {
                text.append('\n');
            }
            text.append(line);
        }
        if (inCue) {
            addCue(cues, startMs, endMs, text.toString());
        }

        Collections.sort(cues, (left, right) -> Long.compare(left.getStartMs(), right.getStartMs()));
        return cues;
    }

    /** 追加字幕条目；时间非法或文本为空时跳过。 */
    private static void addCue(List<SubtitleCue> cues, long startMs, long endMs, String text) {
        if (startMs < 0L || endMs < 0L || endMs < startMs) {
            return;
        }
        String body = text == null ? "" : text.trim();
        if (body.isEmpty()) {
            return;
        }
        cues.add(new SubtitleCue(startMs, endMs, body));
    }

    /**
     * 解析时间戳为毫秒。
     *
     * <p>支持 {@code HH:MM:SS,mmm}、{@code HH:MM:SS.mmm}、{@code MM:SS.mmm} 与省略毫秒的形式；
     * 无法解析时返回 -1。
     */
    static long parseTimestamp(String raw) {
        if (raw == null) {
            return -1L;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return -1L;
        }
        // 去掉 VTT 行内定位参数（如 "align:start position:10%"）。
        value = value.replaceAll("(?i)(align|position|line|size):[^ ]+", "").trim();
        if (value.isEmpty()) {
            return -1L;
        }
        String normalized = value.replace(',', '.');
        String[] parts = normalized.split(":");
        if (parts.length < 2 || parts.length > 3) {
            return -1L;
        }
        try {
            long hours = 0L;
            long minutes;
            long seconds;
            long millis = 0L;
            // 小数部分（毫秒）挂在最后一段上，先剥离再解析整数秒。
            String lastPart = parts[parts.length - 1].trim();
            String secondsText = lastPart;
            if (lastPart.contains(".")) {
                String[] fraction = lastPart.split("\\.");
                if (fraction.length != 2) {
                    return -1L;
                }
                secondsText = fraction[0];
                millis = parseFraction(fraction[1]);
            }
            if (parts.length == 3) {
                hours = Long.parseLong(parts[0].trim());
                minutes = Long.parseLong(parts[1].trim());
                seconds = Long.parseLong(secondsText);
            } else {
                minutes = Long.parseLong(parts[0].trim());
                seconds = Long.parseLong(secondsText);
            }
            if (hours < 0L || minutes < 0L || seconds < 0L || minutes > 59L || seconds > 59L) {
                return -1L;
            }
            return ((hours * 60L + minutes) * 60L + seconds) * 1000L + millis;
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /** 小数部分转毫秒（不足三位补零，超过三位截断）。 */
    private static long parseFraction(String fraction) {
        String padded = (fraction + "000").substring(0, 3);
        try {
            return Long.parseLong(padded);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static boolean isDigits(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
