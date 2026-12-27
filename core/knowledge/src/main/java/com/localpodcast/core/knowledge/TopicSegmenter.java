package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.TranscriptChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 基于相邻分块词汇重合度的自动章节切分与标题/摘要生成。
 *
 * <p>当后续分块与当前章节主题档案的词汇重合度低于阈值，且当前章节已有足够内容时开新章；
 * 同时限制最大章节数与最长跨度，避免章节过碎或过长。所有章节均携带起止时间戳。
 */
public final class TopicSegmenter {

    /** 相邻分块主题重合度低于该值时开始新章节。 */
    private static final double SIMILARITY_THRESHOLD = 0.22d;

    /** 话题突变开新章前当前章节至少累积的字符数。 */
    private static final int MIN_CHAPTER_CHARS = 30;

    /** 按时间跨度强制开新章前当前章节至少包含的块数。 */
    private static final int MIN_CHUNKS_PER_CHAPTER = 2;

    /** 归属为"过短尾章"并回并的字符数上限。 */
    private static final int MIN_TAIL_CHARS = 80;

    /** 最多切出的章节数。 */
    private static final int MAX_CHAPTERS = 12;

    /** 单章最大时间跨度（20 分钟）。 */
    private static final long MAX_CHAPTER_SPAN_MS = 20L * 60L * 1000L;

    private TopicSegmenter() {
    }

    /** 按分块切分章节。 */
    public static List<KnowledgeChapter> segment(List<TranscriptChunk> chunks) {
        List<KnowledgeChapter> chapters = new ArrayList<>();
        if (chunks == null || chunks.isEmpty()) {
            return chapters;
        }
        List<List<TranscriptChunk>> groups = splitGroups(chunks);
        for (List<TranscriptChunk> group : groups) {
            chapters.add(buildChapter(group));
        }
        return chapters;
    }

    private static List<List<TranscriptChunk>> splitGroups(List<TranscriptChunk> chunks) {
        List<List<TranscriptChunk>> groups = new ArrayList<>();
        List<TranscriptChunk> current = new ArrayList<>();
        Set<String> previousTokens = new LinkedHashSet<>();
        int chapterChars = 0;

        for (TranscriptChunk chunk : chunks) {
            Set<String> tokens = TextTokenizer.uniqueTokens(chunk.getText());
            if (current.isEmpty()) {
                current.add(chunk);
                chapterChars = chunk.getText().length();
                previousTokens = tokens;
                continue;
            }
            double similarity = overlapCoefficient(previousTokens, tokens);
            long span = chunk.getEndMs() - current.get(0).getStartMs();
            boolean topicBreak = similarity < SIMILARITY_THRESHOLD
                    && chapterChars >= MIN_CHAPTER_CHARS;
            boolean timeBreak = current.size() >= MIN_CHUNKS_PER_CHAPTER
                    && span > MAX_CHAPTER_SPAN_MS;
            boolean shouldSplit = groups.size() + 1 < MAX_CHAPTERS && (topicBreak || timeBreak);
            if (shouldSplit) {
                groups.add(current);
                current = new ArrayList<>();
                chapterChars = 0;
            }
            current.add(chunk);
            chapterChars += chunk.getText().length();
            previousTokens = tokens;
        }
        if (!current.isEmpty()) {
            groups.add(current);
        }
        // 仅当尾章内容过少（单块且不足 80 字）时并入前一章，避免把完整话题章吞掉。
        if (groups.size() > 1) {
            List<TranscriptChunk> last = groups.get(groups.size() - 1);
            int lastChars = 0;
            for (TranscriptChunk chunk : last) {
                lastChars += chunk.getText().length();
            }
            if (last.size() == 1 && lastChars < MIN_TAIL_CHARS) {
                groups.get(groups.size() - 2).addAll(last);
                groups.remove(groups.size() - 1);
            }
        }
        return groups;
    }

    private static KnowledgeChapter buildChapter(List<TranscriptChunk> group) {
        StringBuilder text = new StringBuilder();
        long startMs = Long.MAX_VALUE;
        long endMs = 0L;
        Map<String, Double> weights = new HashMap<>();
        for (int index = 0; index < group.size(); index++) {
            TranscriptChunk chunk = group.get(index);
            if (index > 0) {
                text.append(' ');
            }
            text.append(chunk.getText());
            startMs = Math.min(startMs, chunk.getStartMs());
            endMs = Math.max(endMs, chunk.getEndMs());
            double positionWeight = index == 0 ? 1.5d : 1.0d;
            for (String word : TextTokenizer.contentWords(chunk.getText())) {
                if (isIntroductoryPhrase(word)) {
                    continue;
                }
                double increment = positionWeight * (1.0d + word.length() * 0.15d);
                weights.merge(word, increment, Double::sum);
            }
        }
        List<String> keywords = topKeywords(weights, 4);
        String title = buildTitle(keywords, text.toString());
        String summary = ExtractiveSummarizer.summarizeOne(text.toString());
        return new KnowledgeChapter(title, startMs, endMs, summary, keywords);
    }

    private static boolean isIntroductoryPhrase(String word) {
        return word.contains("欢迎") || word.contains("收听") || word.contains("今天")
                || word.contains("邀请") || word.contains("本期") || word.contains("这期")
                || word.contains("节目") || word.contains("大家好");
    }

    private static String buildTitle(List<String> keywords, String chapterText) {
        if (keywords.isEmpty()) {
            List<String> sentences = ExtractiveSummarizer.splitSentences(chapterText);
            if (sentences.isEmpty()) {
                return "章节";
            }
            String first = sentences.get(0);
            return first.length() <= 24 ? first : first.substring(0, 24);
        }
        if (keywords.size() == 1) {
            return keywords.get(0);
        }
        return keywords.get(0) + " · " + keywords.get(1);
    }

    /** 按加权词频取 top N 关键词。 */
    static List<String> topKeywords(Map<String, Double> weights, int limit) {
        List<Map.Entry<String, Double>> entries = new ArrayList<>(weights.entrySet());
        entries.sort((left, right) -> {
            int cmp = Double.compare(right.getValue(), left.getValue());
            return cmp != 0 ? cmp : left.getKey().compareTo(right.getKey());
        });
        List<String> result = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, entries.size()); i++) {
            result.add(entries.get(i).getKey());
        }
        return result;
    }

    private static double overlapCoefficient(Set<String> profile, Set<String> candidate) {
        if (profile.isEmpty() || candidate.isEmpty()) {
            return 0.0d;
        }
        int overlap = 0;
        for (String token : candidate) {
            if (profile.contains(token)) {
                overlap++;
            }
        }
        return overlap / (double) Math.min(profile.size(), candidate.size());
    }
}
