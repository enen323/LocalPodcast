package com.localpodcast.core.model.knowledge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 根据转写文本自动切分出的章节。
 */
public final class KnowledgeChapter {

    private final String title;
    private final long startMs;
    private final long endMs;
    private final String summary;
    private final List<String> keywords;

    public KnowledgeChapter(String title, long startMs, long endMs, String summary,
                            List<String> keywords) {
        this.title = title == null ? "" : title.trim();
        this.startMs = Math.max(0L, startMs);
        this.endMs = Math.max(this.startMs, endMs);
        this.summary = summary == null ? "" : summary.trim();
        this.keywords = keywords == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(keywords));
    }

    public String getTitle() {
        return title;
    }

    public long getStartMs() {
        return startMs;
    }

    public long getEndMs() {
        return endMs;
    }

    public String getSummary() {
        return summary;
    }

    public List<String> getKeywords() {
        return keywords;
    }
}
