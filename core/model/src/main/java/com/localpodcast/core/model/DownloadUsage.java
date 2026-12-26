package com.localpodcast.core.model;

/**
 * 下载空间占用快照：已用字节数与配额字节数。
 */
public final class DownloadUsage {

    private final long usedBytes;
    private final long quotaBytes;

    public DownloadUsage(long usedBytes, long quotaBytes) {
        this.usedBytes = usedBytes;
        this.quotaBytes = quotaBytes;
    }

    /** 已用空间（字节）。 */
    public long getUsedBytes() {
        return usedBytes;
    }

    /** 配额上限（字节）。 */
    public long getQuotaBytes() {
        return quotaBytes;
    }

    /** 剩余可用空间（字节，不为负）。 */
    public long getFreeBytes() {
        return Math.max(0L, quotaBytes - usedBytes);
    }

    /** 占用百分比（0~100）。 */
    public int getPercent() {
        if (quotaBytes <= 0L) {
            return 0;
        }
        long percent = usedBytes * 100L / quotaBytes;
        return (int) Math.min(100L, Math.max(0L, percent));
    }
}
