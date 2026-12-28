package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.model.knowledge.TranscriptChunk;
import com.localpodcast.core.model.knowledge.TranscriptSegment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 播客知识卡片生成器：从转写文本生成摘要、自动章节、关键词、人物、书籍与链接。
 *
 * <p>没有转写时允许基于 shownotes 纯文本降级生成摘要与实体（无时间戳章节），
 * 并显式标记 {@link KnowledgeCard#SOURCE_SHOWNOTES} 以免误导用户。
 */
public final class KnowledgeCardGenerator {

    private static final int MIN_TRANSCRIPT_CHARS = 20;

    /** 每张知识卡片的标签（关键词）数量下限。 */
    private static final int MIN_KEYWORDS = 7;

    /** 每张知识卡片的标签（关键词）数量上限。 */
    private static final int MAX_KEYWORDS = 9;

    private KnowledgeCardGenerator() {
    }

    /**
     * 生成知识卡片。
     *
     * @return 既无转写也无 shownotes 时返回 null
     */
    public static KnowledgeCard generate(long episodeId, long feedId, String episodeTitle,
                                         String feedTitle, List<TranscriptSegment> segments,
                                         String shownotesText, long generatedAt) {
        String transcript = TranscriptSegment.joinText(segments);
        boolean hasTranscript = transcript.length() >= MIN_TRANSCRIPT_CHARS;
        String notes = shownotesText == null ? "" : shownotesText.trim();

        if (hasTranscript) {
            List<TranscriptChunk> chunks = TranscriptChunker.chunk(segments, episodeId, feedId);
            List<KnowledgeChapter> chapters = TopicSegmenter.segment(chunks);
            String summary = ExtractiveSummarizer.summarize(transcript, 3);
            Map<String, Long> books = EntityExtractor.extractBooksWithTime(segments);
            Map<String, Long> persons = EntityExtractor.extractPersonsWithTime(segments);
            List<String> personList = EntityExtractor.entitiesInTimeOrder(persons);
            List<String> bookList = EntityExtractor.entitiesInTimeOrder(books);
            List<String> keywords = buildKeywords(chunks, transcript, chapters, personList, bookList);
            List<KnowledgeLink> links = mergeLinks(
                    EntityExtractor.extractLinksWithTime(segments),
                    EntityExtractor.extractLinks(notes, 0L));
            return new KnowledgeCard(episodeId, feedId, episodeTitle, feedTitle, summary,
                    keywords, personList, bookList, links, chapters,
                    generatedAt, KnowledgeCard.SOURCE_TRANSCRIPT);
        }
        if (!notes.isEmpty()) {
            String summary = ExtractiveSummarizer.summarize(notes, 3);
            List<String> persons = EntityExtractor.extractPersons(notes);
            List<String> books = EntityExtractor.extractBooks(notes);
            List<String> keywords = buildKeywords(null, notes, new ArrayList<>(), persons, books);
            List<KnowledgeLink> links = EntityExtractor.extractLinks(notes, 0L);
            return new KnowledgeCard(episodeId, feedId, episodeTitle, feedTitle, summary,
                    keywords, persons, books, links, new ArrayList<>(),
                    generatedAt, KnowledgeCard.SOURCE_SHOWNOTES);
        }
        return null;
    }

    /**
     * 生成 7-9 个标签：优先使用 TF-IDF 关键词，数量不足时用章节关键词、人物、书籍与高频词补齐。
     */
    private static List<String> buildKeywords(List<TranscriptChunk> chunks, String text,
                                              List<KnowledgeChapter> chapters,
                                              List<String> persons, List<String> books) {
        List<String> keywords = new ArrayList<>(chunks == null || chunks.isEmpty()
                ? EntityExtractor.extractKeywords(text, MAX_KEYWORDS)
                : EntityExtractor.extractKeywords(chunks, MAX_KEYWORDS));
        if (keywords.size() < MIN_KEYWORDS) {
            List<String> candidates = new ArrayList<>();
            if (chapters != null) {
                for (KnowledgeChapter chapter : chapters) {
                    candidates.addAll(chapter.getKeywords());
                }
            }
            if (persons != null) {
                candidates.addAll(persons);
            }
            if (books != null) {
                candidates.addAll(books);
            }
            candidates.addAll(rankFallbackKeywords(text));
            for (String candidate : candidates) {
                if (keywords.size() >= MIN_KEYWORDS) {
                    break;
                }
                if (candidate != null && !candidate.trim().isEmpty()
                        && !keywords.contains(candidate)) {
                    keywords.add(candidate);
                }
            }
        }
        if (keywords.size() > MAX_KEYWORDS) {
            keywords = new ArrayList<>(keywords.subList(0, MAX_KEYWORDS));
        }
        return keywords;
    }

    /** 按出现频次对候选词排序，作为关键词数量不足时的补充。 */
    private static List<String> rankFallbackKeywords(String text) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        Map<String, Integer> frequency = new LinkedHashMap<>();
        for (String word : TextTokenizer.contentWords(text)) {
            int count = 0;
            int index = 0;
            while ((index = lower.indexOf(word, index)) >= 0) {
                count++;
                index += word.length();
            }
            frequency.put(word, count);
        }
        List<String> ranked = new ArrayList<>(frequency.keySet());
        ranked.sort((left, right) -> {
            int cmp = Integer.compare(frequency.get(right), frequency.get(left));
            if (cmp != 0) {
                return cmp;
            }
            cmp = Integer.compare(right.length(), left.length());
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(lower.indexOf(left), lower.indexOf(right));
        });
        return ranked;
    }

    private static List<KnowledgeLink> mergeLinks(List<KnowledgeLink> primary,
                                                  List<KnowledgeLink> secondary) {
        List<KnowledgeLink> merged = new ArrayList<>(primary);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (KnowledgeLink link : merged) {
            seen.add(link.getUrl());
        }
        for (KnowledgeLink link : secondary) {
            if (seen.add(link.getUrl())) {
                merged.add(link);
            }
        }
        return merged;
    }
}
