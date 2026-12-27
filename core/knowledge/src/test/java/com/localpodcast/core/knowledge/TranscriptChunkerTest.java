package com.localpodcast.core.knowledge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.knowledge.TranscriptChunk;
import com.localpodcast.core.model.knowledge.TranscriptSegment;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TranscriptChunkerTest {

    @Test
    public void chunkKeepsTimestampsAndSplitsOnLongPause() {
        List<TranscriptSegment> segments = Arrays.asList(
                new TranscriptSegment(1_000L, 5_000L, "第一段介绍远程办公的背景和团队分布。"),
                new TranscriptSegment(5_000L, 9_000L, "第二段说明异步沟通为什么重要，以及如何减少会议。"),
                new TranscriptSegment(70_000L, 74_000L, "第三段聊《深度工作》这本书对专注力的影响。"));
        List<TranscriptChunk> chunks = TranscriptChunker.chunk(segments, 7L, 3L);
        assertTrue(chunks.size() >= 2);
        assertEquals(7L, chunks.get(0).getEpisodeId());
        assertEquals(3L, chunks.get(0).getFeedId());
        assertEquals(1_000L, chunks.get(0).getStartMs());
        assertEquals(9_000L, chunks.get(0).getEndMs());
        TranscriptChunk last = chunks.get(chunks.size() - 1);
        assertEquals(70_000L, last.getStartMs());
        assertEquals(74_000L, last.getEndMs());
        assertTrue(last.getText().contains("深度工作"));
        assertFalse(chunks.get(0).getText().contains("深度工作"));
    }
}
