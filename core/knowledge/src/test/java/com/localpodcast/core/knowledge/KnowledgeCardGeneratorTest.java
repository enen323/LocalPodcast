package com.localpodcast.core.knowledge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class KnowledgeCardGeneratorTest {

    @Test
    public void generatesCardWithChaptersSummaryAndEntities() {
        KnowledgeCard card = KnowledgeCardGenerator.generate(11L, 2L, "远程办公特辑",
                "科技播客", TestFixtures.segments(), null, 1_000L);
        assertNotNull(card);
        assertTrue(card.hasTranscript());
        assertEquals(KnowledgeCard.SOURCE_TRANSCRIPT, card.getSource());
        assertEquals("远程办公特辑", card.getEpisodeTitle());
        assertFalse(card.getSummary().isEmpty());
        assertTrue(card.getKeywords().size() >= 7 && card.getKeywords().size() <= 9);
        assertTrue(card.getBooks().contains("深度工作"));
        assertTrue(card.getPersons().contains("王芳"));
        assertEquals(2, card.getLinks().size());

        List<KnowledgeChapter> chapters = card.getChapters();
        assertTrue(chapters.size() >= 2);
        long previous = -1L;
        for (KnowledgeChapter chapter : chapters) {
            assertFalse(chapter.getTitle().isEmpty());
            assertTrue(chapter.getStartMs() > previous);
            assertTrue(chapter.getEndMs() >= chapter.getStartMs());
            previous = chapter.getStartMs();
        }
        assertEquals(10_000L, chapters.get(0).getStartMs());
    }

    @Test
    public void fallsBackToShownotesWithoutTimestamps() {
        String notes = "本期邀请王芳教授讨论远程办公，推荐《深度工作》，详见 https://example.com/books";
        KnowledgeCard card = KnowledgeCardGenerator.generate(12L, 2L, "节目", "播客",
                new ArrayList<>(), notes, 1_000L);
        assertNotNull(card);
        assertFalse(card.hasTranscript());
        assertTrue(card.getChapters().isEmpty());
        assertTrue(card.getBooks().contains("深度工作"));
        assertTrue(card.getSummary().contains("远程办公") || !card.getSummary().isEmpty());
        assertEquals(1, card.getLinks().size());
        assertTrue(card.getKeywords().size() >= 7 && card.getKeywords().size() <= 9);

        assertNull(KnowledgeCardGenerator.generate(13L, 2L, "空", "播客",
                new ArrayList<>(), "", 1_000L));
    }
}
