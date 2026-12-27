package com.localpodcast.core.model.knowledge;

/**
 * 知识卡片中提取出的链接及其在转写中的首次出现位置。
 */
public final class KnowledgeLink {

    private final String label;
    private final String url;
    private final long startMs;

    public KnowledgeLink(String label, String url, long startMs) {
        this.label = label == null || label.trim().isEmpty() ? url : label.trim();
        this.url = url == null ? "" : url.trim();
        this.startMs = Math.max(0L, startMs);
    }

    public String getLabel() {
        return label;
    }

    public String getUrl() {
        return url;
    }

    public long getStartMs() {
        return startMs;
    }
}
