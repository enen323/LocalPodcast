package com.localpodcast.core.parser.chapters;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.localpodcast.core.model.Chapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Podcasting 2.0 章节 JSON 解析器。
 *
 * <p><b>时间约定</b>：数值型 {@code startTime} / {@code endTime} 默认按<b>秒</b>解析
 * （Podcasting 2.0 规范）；当数值超过 86400（24 小时，按秒解释不合常理）时按<b>毫秒</b>解析，
 * 以兼容误用毫秒的源。显式字段 {@code startTimeMillis} / {@code endTimeMillis} 始终按毫秒解析，
 * 优先级最高。字符串型时间支持 {@code HH:MM:SS}、{@code HH:MM:SS.mmm} 与纯秒数。
 *
 * <p>解析非法 JSON、缺失字段或缺少章节数组时返回空列表，不抛出异常。
 */
public final class ChaptersParser {

    /** 24 小时（秒）；超过该值的数值型时间按毫秒解释。 */
    private static final long SECONDS_THRESHOLD = 86400L;

    private ChaptersParser() {
    }

    /**
     * 解析章节 JSON。
     *
     * @param json 章节 JSON 文本
     * @return 章节列表（按起始时间升序）；解析失败时返回空列表
     */
    public static List<Chapter> parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        JsonElement root;
        try {
            root = JsonParser.parseString(json);
        } catch (RuntimeException e) {
            return Collections.emptyList();
        }
        if (root == null || !root.isJsonObject()) {
            return Collections.emptyList();
        }
        JsonObject rootObject = root.getAsJsonObject();
        JsonArray array = null;
        if (rootObject.has("chapters") && rootObject.get("chapters").isJsonArray()) {
            array = rootObject.getAsJsonArray("chapters");
        } else if (rootObject.has("toc") && rootObject.get("toc").isJsonArray()) {
            array = rootObject.getAsJsonArray("toc");
        }
        if (array == null) {
            return Collections.emptyList();
        }
        return parseArray(array);
    }

    /**
     * 解析章节数组。
     */
    public static List<Chapter> parseArray(JsonArray array) {
        List<Chapter> chapters = new ArrayList<>();
        if (array == null) {
            return chapters;
        }
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            Chapter chapter = parseChapter(element.getAsJsonObject());
            if (chapter != null) {
                chapters.add(chapter);
            }
        }
        Collections.sort(chapters, (left, right) -> Long.compare(left.getStartMs(), right.getStartMs()));
        fillMissingEndTimes(chapters);
        return chapters;
    }

    /**
     * 补齐缺失的结束时间。
     *
     * <p>章节没有显式 {@code endTime} 时，按 Podcasting 2.0 的语义以下一个章节的起始时间作为结束时间；
     * 最后一个章节没有后继者时保持结束时间未知。
     */
    private static void fillMissingEndTimes(List<Chapter> chapters) {
        for (int i = 0; i + 1 < chapters.size(); i++) {
            Chapter chapter = chapters.get(i);
            if (chapter.getEndMs() == Chapter.UNKNOWN_END) {
                chapters.set(i, new Chapter(chapter.getTitle(), chapter.getStartMs(),
                        chapters.get(i + 1).getStartMs(), chapter.getImageUrl(), chapter.getLink()));
            }
        }
    }

    /** 解析单个章节对象；缺少有效起始时间时返回 null。 */
    private static Chapter parseChapter(JsonObject object) {
        Long startMs = readTime(object, "startTime", "startTimeMillis", "start", "startTimeSeconds");
        if (startMs == null || startMs < 0L) {
            return null;
        }
        Long endMs = readTime(object, "endTime", "endTimeMillis", "end", "endTimeSeconds");
        if (endMs != null && endMs < startMs) {
            endMs = null;
        }
        String title = readString(object, "title", "name");
        String image = readString(object, "img", "image", "imageUrl");
        String link = readString(object, "url", "link", "href");
        return new Chapter(title, startMs, endMs == null ? Chapter.UNKNOWN_END : endMs, image, link);
    }

    /**
     * 读取时间字段：优先毫秒字段，其次按秒解析。
     */
    private static Long readTime(JsonObject object, String secondsKey, String millisKey,
                                 String fallbackSecondsKey, String fallbackSecondsKey2) {
        if (object.has(millisKey) && !object.get(millisKey).isJsonNull()) {
            Long millis = readNumber(object.get(millisKey));
            if (millis != null) {
                return millis;
            }
        }
        if (object.has(secondsKey) && !object.get(secondsKey).isJsonNull()) {
            Long value = readTimeValue(object.get(secondsKey));
            if (value != null) {
                return value;
            }
        }
        if (object.has(fallbackSecondsKey) && !object.get(fallbackSecondsKey).isJsonNull()) {
            Long value = readTimeValue(object.get(fallbackSecondsKey));
            if (value != null) {
                return value;
            }
        }
        if (object.has(fallbackSecondsKey2) && !object.get(fallbackSecondsKey2).isJsonNull()) {
            Long value = readTimeValue(object.get(fallbackSecondsKey2));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /**
     * 解析时间值：数值按秒（超过 24 小时按毫秒），字符串按时间戳或秒数。
     */
    static Long readTimeValue(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonPrimitive()) {
            JsonPrimitiveHolder holder = JsonPrimitiveHolder.of(element);
            if (holder.isString) {
                return parseTimeString(holder.text);
            }
            if (holder.isNumber) {
                return fromSeconds(holder.number);
            }
        }
        return null;
    }

    /** 秒数转毫秒；超过 24 小时的数值按毫秒解释。 */
    static long fromSeconds(double seconds) {
        if (seconds >= SECONDS_THRESHOLD) {
            return Math.round(seconds);
        }
        return Math.round(seconds * 1000d);
    }

    /** 解析字符串时间：{@code HH:MM:SS(.mmm)} 或纯秒数。 */
    static Long parseTimeString(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.indexOf(':') >= 0) {
            String normalized = value.replace(',', '.');
            String[] parts = normalized.split(":");
            if (parts.length < 2 || parts.length > 3) {
                return null;
            }
            try {
                long hours = parts.length == 3 ? Long.parseLong(parts[0].trim()) : 0L;
                long minutes = Long.parseLong(parts[1].trim());
                // 小数部分（毫秒）挂在最后一段上，先剥离再解析整数秒。
                String lastPart = parts[parts.length - 1].trim();
                String secondsText = lastPart;
                long millis = 0L;
                if (lastPart.contains(".")) {
                    String[] fraction = lastPart.split("\\.");
                    if (fraction.length != 2) {
                        return null;
                    }
                    secondsText = fraction[0];
                    millis = Long.parseLong((fraction[1] + "000").substring(0, 3));
                }
                long seconds = Long.parseLong(secondsText);
                if (minutes < 0L || seconds < 0L || minutes > 59L || seconds > 59L) {
                    return null;
                }
                return ((hours * 60L + minutes) * 60L + seconds) * 1000L + millis;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        try {
            return fromSeconds(Double.parseDouble(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String readString(JsonObject object, String... keys) {
        for (String key : keys) {
            if (!object.has(key) || object.get(key).isJsonNull()) {
                continue;
            }
            JsonElement element = object.get(key);
            if (!element.isJsonPrimitive()) {
                continue;
            }
            JsonPrimitiveHolder holder = JsonPrimitiveHolder.of(element);
            if (holder.isString && !holder.text.trim().isEmpty()) {
                return holder.text.trim();
            }
        }
        return "";
    }

    private static Long readNumber(JsonElement element) {
        if (element == null || !element.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitiveHolder holder = JsonPrimitiveHolder.of(element);
        if (holder.isNumber) {
            return Math.round(holder.number);
        }
        if (holder.isString) {
            try {
                return Math.round(Double.parseDouble(holder.text.trim()));
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    /** Gson 原始值的轻量包装，避免直接依赖 Gson's Primitive 类型名。 */
    private static final class JsonPrimitiveHolder {
        private final boolean isString;
        private final boolean isNumber;
        private final String text;
        private final double number;

        private JsonPrimitiveHolder(boolean isString, boolean isNumber, String text, double number) {
            this.isString = isString;
            this.isNumber = isNumber;
            this.text = text;
            this.number = number;
        }

        static JsonPrimitiveHolder of(JsonElement element) {
            if (element == null || !element.isJsonPrimitive()) {
                return new JsonPrimitiveHolder(false, false, "", 0d);
            }
            com.google.gson.JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isString()) {
                return new JsonPrimitiveHolder(true, false, primitive.getAsString(), 0d);
            }
            if (primitive.isNumber()) {
                return new JsonPrimitiveHolder(false, true, primitive.getAsString(), primitive.getAsDouble());
            }
            return new JsonPrimitiveHolder(false, false, primitive.getAsString(), 0d);
        }
    }
}
