package com.localpodcast.core.model.knowledge;

/**
 * 转写文本中的一个时间片段（由 SRT/VTT 字幕条目规范化而来）。
 */
public final class TranscriptSegment {

    private final long startMs;
    private final long endMs;
    private final String text;

    public TranscriptSegment(long startMs, long endMs, String text) {
        this.startMs = Math.max(0L, startMs);
        this.endMs = Math.max(this.startMs, endMs);
        this.text = text == null ? "" : text.trim();
    }

    /** 起始时间（毫秒）。 */
    public long getStartMs() {
        return startMs;
    }

    /** 结束时间（毫秒）。 */
    public long getEndMs() {
        return endMs;
    }

    /** 转写正文。 */
    public String getText() {
        return text;
    }

    /** 拼接多个片段的文本，用空格分隔。 */
    public static String joinText(java.util.List<TranscriptSegment> segments) {
        if (segments == null || segments.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (TranscriptSegment segment : segments) {
            if (segment == null || segment.text.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(segment.text);
        }
        return builder.toString();
    }
}
