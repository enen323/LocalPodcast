package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.model.knowledge.TranscriptChunk;
import com.localpodcast.core.model.knowledge.TranscriptSegment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 播客知识卡片生成器：从转写文本生成摘要、自动章节、关键词、人物、书籍与链接。
 *
 * <p>没有转写时允许基于 shownotes 纯文本降级生成摘要与实体（无时间戳章节），
 * 并显式标记 {@link KnowledgeCard#SOURCE_SHOWNOTES} 以免误导用户。
 */
public final class KnowledgeCardGenerator {

    private static final int MIN_TRANSCRIPT_CHARS = 20;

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
            List<String> keywords = EntityExtractor.extractKeywords(chunks, 12);
            Map<String, Long> books = EntityExtractor.extractBooksWithTime(segments);
            Map<String, Long> persons = EntityExtractor.extractPersonsWithTime(segments);
            List<KnowledgeLink> links = mergeLinks(
                    EntityExtractor.extractLinksWithTime(segments),
                    EntityExtractor.extractLinks(notes, 0L));
            return new KnowledgeCard(episodeId, feedId, episodeTitle, feedTitle, summary,
                    keywords, EntityExtractor.entitiesInTimeOrder(persons),
                    EntityExtractor.entitiesInTimeOrder(books), links, chapters,
                    generatedAt, KnowledgeCard.SOURCE_TRANSCRIPT);
        }
        if (!notes.isEmpty()) {
            String summary = ExtractiveSummarizer.summarize(notes, 3);
            List<String> keywords = EntityExtractor.extractKeywords(notes, 12);
            List<String> persons = EntityExtractor.extractPersons(notes);
            List<String> books = EntityExtractor.extractBooks(notes);
            List<KnowledgeLink> links = EntityExtractor.extractLinks(notes, 0L);
            return new KnowledgeCard(episodeId, feedId, episodeTitle, feedTitle, summary,
                    keywords, persons, books, links, new ArrayList<>(),
                    generatedAt, KnowledgeCard.SOURCE_SHOWNOTES);
        }
        return null;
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
