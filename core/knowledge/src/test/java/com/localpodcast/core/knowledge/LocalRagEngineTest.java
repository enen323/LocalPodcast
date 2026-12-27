package com.localpodcast.core.knowledge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.TranscriptChunk;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class LocalRagEngineTest {

    private static List<LocalRagEngine.ChunkDoc> docs(long episodeId, String title) {
        List<TranscriptChunk> chunks = TranscriptChunker.chunk(TestFixtures.segments(), episodeId, 2L);
        List<LocalRagEngine.ChunkDoc> docs = new ArrayList<>();
        KnowledgeCard card = KnowledgeCardGenerator.generate(episodeId, 2L, title, "科技播客",
                TestFixtures.segments(), null, 1_000L);
        for (TranscriptChunk chunk : chunks) {
            docs.add(new LocalRagEngine.ChunkDoc(chunk, title, "科技播客", card));
        }
        return docs;
    }

    @Test
    public void answersBooksQuestionWithTimestampCitations() {
        AnswerResult result = LocalRagEngine.answer("这期讲了哪些书？", docs(7L, "远程办公特辑"), 7L);
        assertTrue(result.hasEvidence());
        assertTrue(result.getAnswer().contains("深度工作"));
        assertTrue(result.getAnswer().contains("远程办公指南"));
        assertFalse(result.getCitations().isEmpty());
        for (AnswerCitation citation : result.getCitations()) {
            assertEquals(7L, citation.getEpisodeId());
            assertTrue(citation.getStartMs() >= 90_000L);
            assertFalse(citation.getExcerpt().isEmpty());
        }
    }

    @Test
    public void answersOpinionQuestionWithTimestamp() {
        AnswerResult result = LocalRagEngine.answer("嘉宾对远程办公的观点是什么？",
                docs(7L, "远程办公特辑"), 7L);
        assertEquals(LocalRagEngine.Intent.OPINION, LocalRagEngine.detectIntent("嘉宾对远程办公的观点是什么？"));
        assertTrue(result.hasEvidence());
        assertTrue(result.getAnswer().contains("团队信任") || result.getAnswer().contains("异步沟通"));
        assertFalse(result.getCitations().isEmpty());
        assertTrue(result.getCitations().get(0).getStartMs() > 0L);
    }

    @Test
    public void searchesWholeLibraryAndDoesNotFabricateWhenNoEvidence() {
        List<LocalRagEngine.ChunkDoc> library = new ArrayList<>(docs(7L, "远程办公特辑"));
        library.addAll(docs(8L, "另一期节目"));
        AnswerResult result = LocalRagEngine.answer("这期讲了哪些书？", library, 0L);
        assertTrue(result.hasEvidence());
        assertTrue(result.getAnswer().contains("深度工作"));
        assertTrue(result.getCitations().stream().anyMatch(c -> c.getEpisodeId() == 7L)
                || result.getCitations().stream().anyMatch(c -> c.getEpisodeId() == 8L));

        AnswerResult missing = LocalRagEngine.answer("量子计算在航天中的应用是什么？",
                library, 0L);
        assertFalse(missing.hasEvidence());
        assertTrue(missing.getCitations().isEmpty());
        assertTrue(missing.getAnswer().contains("未找到"));
    }

    @Test
    public void detectsAllSupportedIntents() {
        assertEquals(LocalRagEngine.Intent.BOOKS, LocalRagEngine.detectIntent("推荐了哪些书？"));
        assertEquals(LocalRagEngine.Intent.PERSONS, LocalRagEngine.detectIntent("嘉宾是谁？"));
        assertEquals(LocalRagEngine.Intent.LINKS, LocalRagEngine.detectIntent("有没有参考链接？"));
        assertEquals(LocalRagEngine.Intent.SUMMARY, LocalRagEngine.detectIntent("总结一下这期"));
        assertEquals(LocalRagEngine.Intent.CHAPTERS, LocalRagEngine.detectIntent("这期分几个章节？"));
    }
}
