package com.localpodcast.core.model;

/**
 * OPML 导出结果。
 */
public final class OpmlExportResult {

    private final String xml;
    private final int feedCount;

    public OpmlExportResult(String xml, int feedCount) {
        this.xml = xml;
        this.feedCount = feedCount;
    }

    /** 生成的 OPML 2.0 文本。 */
    public String getXml() {
        return xml;
    }

    /** 导出的订阅数量。 */
    public int getFeedCount() {
        return feedCount;
    }
}
