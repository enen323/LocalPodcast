package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.TranscriptChunk;
import com.localpodcast.core.model.knowledge.TranscriptSegment;

import java.util.ArrayList;
import java.util.List;

/**
 * 把带时间戳的转写片段合并为适合检索与话题分析的语义块。
 *
 * <p>按长度上限与相邻片段间停顿切分，每一块保留首片段的起始时间与末片段的结束时间，
 * 从而保证任何检索命中都能精确跳转到原音频位置。
 */
public final class TranscriptChunker {

    /** 单块目标最大字符数。 */
    public static final int MAX_CHARS = 320;

    /** 单块触发切分的最小字符数。 */
    private static final int MIN_CHARS = 80;

    /** 相邻字幕停顿超过该阈值时优先切块（毫秒）。 */
    private static final long GAP_MS = 4_000L;

    private TranscriptChunker() {
    }

    /**
     * 生成分块。
     *
     * @param segments  按时间升序的字幕片段
     * @param episodeId 剧集 id
     * @param feedId    订阅 id
     * @return 非空分块列表
     */
    public static List<TranscriptChunk> chunk(List<TranscriptSegment> segments,
                                              long episodeId, long feedId) {
        List<TranscriptChunk> chunks = new ArrayList<>();
        if (segments == null || segments.isEmpty()) {
            return chunks;
        }
        StringBuilder buffer = new StringBuilder();
        long startMs = -1L;
        long endMs = -1L;
        long previousEndMs = -1L;

        for (TranscriptSegment segment : segments) {
            if (segment == null || segment.getText().isEmpty()) {
                continue;
            }
            if (startMs < 0L) {
                startMs = segment.getStartMs();
            }
            boolean gapBreak = previousEndMs >= 0L
                    && segment.getStartMs() - previousEndMs >= GAP_MS
                    && buffer.length() >= MIN_CHARS / 2;
            boolean lengthBreak = buffer.length() >= MIN_CHARS
                    && buffer.length() + segment.getText().length() > MAX_CHARS;
            if (gapBreak || lengthBreak) {
                chunks.add(new TranscriptChunk(episodeId, feedId, startMs, endMs, buffer.toString()));
                buffer.setLength(0);
                startMs = segment.getStartMs();
            }
            if (buffer.length() > 0) {
                buffer.append(' ');
            }
            buffer.append(segment.getText());
            endMs = segment.getEndMs();
            previousEndMs = endMs;
        }
        if (buffer.length() > 0 && startMs >= 0L) {
            chunks.add(new TranscriptChunk(episodeId, feedId, startMs, endMs, buffer.toString()));
        }
        return chunks;
    }
}
