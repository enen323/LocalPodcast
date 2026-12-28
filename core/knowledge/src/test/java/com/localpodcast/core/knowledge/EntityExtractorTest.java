package com.localpodcast.core.knowledge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.model.knowledge.TranscriptSegment;

import org.junit.Test;

import java.util.List;
import java.util.Map;

public class EntityExtractorTest {

    @Test
    public void extractsBooksPersonsLinksAndTimes() {
        List<TranscriptSegment> segments = TestFixtures.segments();
        Map<String, Long> books = EntityExtractor.extractBooksWithTime(segments);
        assertTrue(books.containsKey("深度工作"));
        assertTrue(books.containsKey("远程办公指南"));
        assertTrue(books.containsKey("高效能人士的七个习惯"));
        assertEquals(Long.valueOf(90_000L), books.get("深度工作"));

        Map<String, Long> persons = EntityExtractor.extractPersonsWithTime(segments);
        assertTrue(persons.containsKey("王芳"));
        assertFalse(persons.containsKey("主持人"));
        long personTime = persons.get("王芳");
        assertTrue(personTime >= 10_000L && personTime <= 18_000L);

        List<KnowledgeLink> links = EntityExtractor.extractLinksWithTime(segments);
        assertEquals(2, links.size());
        assertTrue(links.get(0).getUrl().contains("remote-guide"));
        assertEquals(90_000L, links.get(0).getStartMs());
    }

    @Test
    public void extractsKeywordsFromSegments() {
        List<String> keywords = EntityExtractor.extractKeywords(
                TranscriptChunker.chunk(TestFixtures.segments(), 1L, 1L), 8);
        assertFalse(keywords.isEmpty());
        assertTrue(keywords.stream().anyMatch(word -> word.contains("远程") || word.contains("团队")));
    }
}
