package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.model.knowledge.TranscriptChunk;
import com.localpodcast.core.model.knowledge.TranscriptSegment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 实体与关键词提取：书名、人物、链接与 TF-IDF 关键词。
 *
 * <p>规则驱动、纯本地运行；实体同时记录首次出现的时间戳，便于知识卡片直接跳转播放。
 */
public final class EntityExtractor {

    private static final Pattern BOOK_PATTERN = Pattern.compile("《([^》\\n]{1,60})》");
    private static final Pattern PERSON_ROLE_PATTERN = Pattern.compile(
            "([\\u4e00-\\u9fa5]{2,4})(?=(?:教授|博士|老师|先生|女士|说|认为|表示|提到|指出|分享|嘉宾|主持人))");
    private static final Pattern PERSON_SPEAKER_PATTERN = Pattern.compile(
            "(?:主持人|嘉宾|主持|Host|Guest)\\s*[:：]\\s*([\\u4e00-\\u9fa5]{2,4}|[A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)");
    private static final Pattern PERSON_EN_PATTERN = Pattern.compile(
            "\\b(?:Mr\\.|Ms\\.|Mrs\\.|Dr\\.|Professor)\\s+([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)");
    /** 中文称谓/介绍词后紧跟的英文姓名，如"嘉宾 Lucas Da Costa"。 */
    private static final Pattern PERSON_INTRO_EN_PATTERN = Pattern.compile(
            "(?:嘉宾|主持人|主持|邀请到|我是|采访)\\s*([A-Z][a-zA-Z]+(?:\\s+[A-Z][a-zA-Z]+){0,2})");
    private static final Pattern LINK_PATTERN = Pattern.compile(
            "https?://[^\\s<>\"'）)】\\]]+");

    private static final Set<String> NON_PERSON_WORDS = new HashSet<>(Arrays.asList(
            "我们", "你们", "他们", "大家", "各位", "这位", "一位", "很多", "每个", "这个", "那个",
            "这些", "那些", "主持", "主持人", "嘉宾", "作者", "听众", "朋友", "今天", "现在",
            "刚才", "其实", "所以", "而且", "不过", "关于", "以及", "录音", "现场", "节目",
            "教授", "博士", "老师", "先生", "女士", "有人", "不少", "两位", "三位", "几位"));

    /** 人名中不应出现的代词与虚词字符。 */
    private static final String PERSON_FORBIDDEN_CHARS =
            "我你他她它们这那其也就都还很又不没要会能可让使为以只才再先已将却比说吗呢吧啊呀着过了地得";

    private static final char[] BAD_PERSON_TAILS = {
            '的', '了', '和', '与', '在', '是', '把', '被', '对', '从', '到', '这', '那', '就', '都', '也'
    };

    /** 人名前后常见的称谓/引导词，剥离后再判定候选是否为真实人名。 */
    private static final String[] PERSON_PREFIXES = {
            "主持人", "嘉宾", "这位", "一位", "我是", "我们是", "有请", "欢迎", "今天", "请到"
    };
    private static final String[] PERSON_SUFFIXES = {
            "教授", "博士", "老师", "先生", "女士", "嘉宾", "主持人"
    };

    private static final int MAX_PERSONS = 12;

    private EntityExtractor() {
    }

    /** 提取书名（《...》），去重并保持首次出现顺序。 */
    public static List<String> extractBooks(String text) {
        return new ArrayList<>(collectFirstOccurrence(CollectionsWithTime.single(text), BOOK_PATTERN).keySet());
    }

    /** 从转写片段中精确提取书名及首次出现时间。 */
    public static Map<String, Long> extractBooksWithTime(List<TranscriptSegment> segments) {
        return collectFirstOccurrence(CollectionsWithTime.fromSegments(segments), BOOK_PATTERN);
    }

    /** 从分块中提取书名及首次出现时间。 */
    public static Map<String, Long> extractBooksFromChunks(List<TranscriptChunk> chunks) {
        return collectFirstOccurrence(CollectionsWithTime.fromChunks(chunks), BOOK_PATTERN);
    }

    /** 提取人物名：从称谓模式、主持人/嘉宾标签与英文称谓中抽取。 */
    public static List<String> extractPersons(String text) {
        return new ArrayList<>(rankPersons(CollectionsWithTime.single(text)).keySet());
    }

    /** 从转写片段中提取人物名及首次出现时间。 */
    public static Map<String, Long> extractPersonsWithTime(List<TranscriptSegment> segments) {
        return rankPersons(CollectionsWithTime.fromSegments(segments));
    }

    /** 从分块中提取人物名及首次出现时间。 */
    public static Map<String, Long> extractPersonsFromChunks(List<TranscriptChunk> chunks) {
        return rankPersons(CollectionsWithTime.fromChunks(chunks));
    }

    /** 提取 URL 链接，附首次出现位置。 */
    public static List<KnowledgeLink> extractLinks(String text, long startMs) {
        return collectLinks(CollectionsWithTime.single(text, startMs));
    }

    /** 从转写片段中提取 URL 链接。 */
    public static List<KnowledgeLink> extractLinksWithTime(List<TranscriptSegment> segments) {
        return collectLinks(CollectionsWithTime.fromSegments(segments));
    }

    /** 从分块中提取 URL 链接。 */
    public static List<KnowledgeLink> extractLinksFromChunks(List<TranscriptChunk> chunks) {
        return collectLinks(CollectionsWithTime.fromChunks(chunks));
    }

    /** 用 TF-IDF 从分块中提取关键词。 */
    public static List<String> extractKeywords(List<TranscriptChunk> chunks, int limit) {
        if (chunks == null || chunks.isEmpty()) {
            return new ArrayList<>();
        }
        int documentCount = chunks.size();
        Map<String, Integer> documentFrequency = new HashMap<>();
        Map<String, Integer> termFrequency = new HashMap<>();
        for (TranscriptChunk chunk : chunks) {
            Set<String> candidates = new HashSet<>(TextTokenizer.contentWords(chunk.getText()));
            for (String word : candidates) {
                documentFrequency.merge(word, 1, Integer::sum);
            }
            for (String word : TextTokenizer.contentWords(chunk.getText())) {
                termFrequency.merge(word, 1, Integer::sum);
            }
        }
        Map<String, Double> scores = new HashMap<>();
        for (Map.Entry<String, Integer> entry : termFrequency.entrySet()) {
            String word = entry.getKey();
            int df = documentFrequency.containsKey(word) ? documentFrequency.get(word) : 1;
            double idf = Math.log(1.0d + documentCount / (1.0d + df));
            double lengthWeight = 1.0d + 0.15d * Math.min(6, word.length());
            scores.put(word, entry.getValue() * idf * lengthWeight);
        }
        return TopicSegmenter.topKeywords(scores, limit);
    }

    /** 无分块时从纯文本提取关键词。 */
    public static List<String> extractKeywords(String text, int limit) {
        List<TranscriptChunk> chunks = new ArrayList<>();
        List<String> sentences = ExtractiveSummarizer.splitSentences(text);
        long position = 0L;
        for (String sentence : sentences) {
            chunks.add(new TranscriptChunk(0L, 0L, position, position + 1000L, sentence));
            position += 1000L;
        }
        if (chunks.isEmpty() && text != null && !text.trim().isEmpty()) {
            chunks.add(new TranscriptChunk(0L, 0L, 0L, 1000L, text));
        }
        return extractKeywords(chunks, limit);
    }

    private static Map<String, Long> collectFirstOccurrence(List<TimeText> items, Pattern pattern) {
        Map<String, Long> firstSeen = new LinkedHashMap<>();
        for (TimeText item : items) {
            Matcher matcher = pattern.matcher(item.text);
            while (matcher.find()) {
                String key = normalizeEntity(matcher.group(1));
                if (!key.isEmpty()) {
                    firstSeen.putIfAbsent(key, item.startMs);
                }
            }
        }
        return firstSeen;
    }

    private static Map<String, Long> rankPersons(List<TimeText> items) {
        Map<String, Long> firstSeen = new LinkedHashMap<>();
        Map<String, Integer> frequency = new HashMap<>();
        Function<String, List<String>> extractor = text -> {
            List<String> names = new ArrayList<>();
            addMatches(names, PERSON_SPEAKER_PATTERN, text);
            addMatches(names, PERSON_ROLE_PATTERN, text);
            addMatches(names, PERSON_EN_PATTERN, text);
            addMatches(names, PERSON_INTRO_EN_PATTERN, text);
            return names;
        };
        for (TimeText item : items) {
            for (String rawName : extractor.apply(item.text)) {
                String name = cleanPersonName(rawName);
                if (!isPlausiblePerson(name)) {
                    continue;
                }
                firstSeen.putIfAbsent(name, item.startMs);
                frequency.merge(name, 1, Integer::sum);
            }
        }
        List<Map.Entry<String, Long>> entries = new ArrayList<>(firstSeen.entrySet());
        entries.sort((left, right) -> {
            int cmp = Integer.compare(frequency.getOrDefault(right.getKey(), 0),
                    frequency.getOrDefault(left.getKey(), 0));
            return cmp != 0 ? cmp : Long.compare(left.getValue(), right.getValue());
        });
        Map<String, Long> result = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(MAX_PERSONS, entries.size()); i++) {
            Map.Entry<String, Long> entry = entries.get(i);
            result.put(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private static void addMatches(List<String> target, Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            target.add(normalizeEntity(matcher.group(1)));
        }
    }

    private static String normalizeEntity(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("\\s+", " ").trim();
    }

    /** 剥离人名候选中的称谓与引导词，例如"嘉宾王芳" → "王芳"、"王芳教授" → "王芳"。 */
    private static String cleanPersonName(String raw) {
        String value = normalizeEntity(raw);
        boolean changed;
        do {
            changed = false;
            for (String prefix : PERSON_PREFIXES) {
                if (value.startsWith(prefix) && value.length() > prefix.length()) {
                    value = value.substring(prefix.length());
                    changed = true;
                    break;
                }
            }
            for (String suffix : PERSON_SUFFIXES) {
                if (value.endsWith(suffix) && value.length() > suffix.length()) {
                    value = value.substring(0, value.length() - suffix.length());
                    changed = true;
                    break;
                }
            }
        } while (changed);
        return value;
    }

    private static boolean isPlausiblePerson(String name) {
        if (name.length() < 2 || NON_PERSON_WORDS.contains(name)) {
            return false;
        }
        // 人名不应包含代词/虚词字符，避免把"他还""我也"这类跨词片段当成人物。
        for (int i = 0; i < name.length(); i++) {
            if (PERSON_FORBIDDEN_CHARS.indexOf(name.charAt(i)) >= 0) {
                return false;
            }
        }
        char last = name.charAt(name.length() - 1);
        for (char bad : BAD_PERSON_TAILS) {
            if (last == bad) {
                return false;
            }
        }
        for (String prefix : NON_PERSON_WORDS) {
            if (name.startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }

    private static List<KnowledgeLink> collectLinks(List<TimeText> items) {
        Map<String, KnowledgeLink> links = new LinkedHashMap<>();
        for (TimeText item : items) {
            Matcher matcher = LINK_PATTERN.matcher(item.text);
            while (matcher.find()) {
                String url = trimTrailingPunctuation(matcher.group());
                if (!url.isEmpty()) {
                    links.putIfAbsent(url, new KnowledgeLink(url, url, item.startMs));
                }
            }
        }
        return new ArrayList<>(links.values());
    }

    private static String trimTrailingPunctuation(String url) {
        String value = url;
        while (!value.isEmpty() && ".,;:!?，。；：！？、".indexOf(value.charAt(value.length() - 1)) >= 0) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    /** 按首次出现时间升序排列实体名。 */
    public static List<String> entitiesInTimeOrder(Map<String, Long> entities) {
        List<Map.Entry<String, Long>> entries = new ArrayList<>(entities.entrySet());
        entries.sort(Comparator.comparingLong(Map.Entry::getValue));
        List<String> result = new ArrayList<>();
        for (Map.Entry<String, Long> entry : entries) {
            result.add(entry.getKey());
        }
        return result;
    }

    /** 文本与时间的有序对，供实体提取统一遍历。 */
    private static final class TimeText {
        private final String text;
        private final long startMs;

        private TimeText(String text, long startMs) {
            this.text = text == null ? "" : text;
            this.startMs = Math.max(0L, startMs);
        }
    }

    private static final class CollectionsWithTime {
        private CollectionsWithTime() {
        }

        private static List<TimeText> single(String text) {
            return single(text, 0L);
        }

        private static List<TimeText> single(String text, long startMs) {
            List<TimeText> result = new ArrayList<>();
            result.add(new TimeText(text, startMs));
            return result;
        }

        private static List<TimeText> fromSegments(List<TranscriptSegment> segments) {
            List<TimeText> result = new ArrayList<>();
            if (segments != null) {
                for (TranscriptSegment segment : segments) {
                    result.add(new TimeText(segment.getText(), segment.getStartMs()));
                }
            }
            return result;
        }

        private static List<TimeText> fromChunks(List<TranscriptChunk> chunks) {
            List<TimeText> result = new ArrayList<>();
            if (chunks != null) {
                for (TranscriptChunk chunk : chunks) {
                    result.add(new TimeText(chunk.getText(), chunk.getStartMs()));
                }
            }
            return result;
        }
    }

    /** 便于日志与测试的格式。 */
    public static String formatTime(long startMs) {
        long totalSeconds = Math.max(0L, startMs) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        return hours > 0L
                ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
                : String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }
}
