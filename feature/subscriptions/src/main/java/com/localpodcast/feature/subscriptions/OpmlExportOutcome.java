package com.localpodcast.feature.subscriptions;

import java.io.File;

/**
 * OPML 导出结果：生成的文件与订阅数量。
 */
public final class OpmlExportOutcome {

    private final File file;
    private final int feedCount;

    public OpmlExportOutcome(File file, int feedCount) {
        this.file = file;
        this.feedCount = feedCount;
    }

    /** 导出的文件。 */
    public File getFile() {
        return file;
    }

    /** 导出的订阅数量。 */
    public int getFeedCount() {
        return feedCount;
    }
}
