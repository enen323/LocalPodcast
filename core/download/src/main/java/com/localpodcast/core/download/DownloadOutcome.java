package com.localpodcast.core.download;

/**
 * 单次下载尝试的结果。
 */
public final class DownloadOutcome {

    /** 结果类型。 */
    public enum Type {

        /** 下载完成，文件已原子重命名为最终文件。 */
        COMPLETED,

        /** 可重试故障（超时、IO 错误、5xx、429 等）。 */
        RETRYABLE_ERROR,

        /** 永久故障（400/401/403/404/410 等），不自动重试。 */
        PERMANENT_ERROR,

        /** 用户暂停或取消，保留已下载字节。 */
        CANCELLED
    }

    private final Type type;
    private final String message;
    private final long bytesDownloaded;
    private final long totalBytes;
    private final String etag;
    private final String lastModified;
    private final String localPath;

    private DownloadOutcome(Type type, String message, long bytesDownloaded, long totalBytes,
                            String etag, String lastModified, String localPath) {
        this.type = type;
        this.message = message;
        this.bytesDownloaded = bytesDownloaded;
        this.totalBytes = totalBytes;
        this.etag = etag;
        this.lastModified = lastModified;
        this.localPath = localPath;
    }

    /** 下载完成。 */
    public static DownloadOutcome completed(String localPath, long bytes, String etag,
                                            String lastModified) {
        return new DownloadOutcome(Type.COMPLETED, null, bytes, bytes, etag, lastModified, localPath);
    }

    /** 可重试故障。 */
    public static DownloadOutcome retryable(String message, long bytesDownloaded, long totalBytes) {
        return new DownloadOutcome(Type.RETRYABLE_ERROR, message, bytesDownloaded, totalBytes,
                null, null, null);
    }

    /** 永久故障。 */
    public static DownloadOutcome permanent(String message, long bytesDownloaded, long totalBytes) {
        return new DownloadOutcome(Type.PERMANENT_ERROR, message, bytesDownloaded, totalBytes,
                null, null, null);
    }

    /** 已取消（暂停或删除）。 */
    public static DownloadOutcome cancelled(String message, long bytesDownloaded, long totalBytes) {
        return new DownloadOutcome(Type.CANCELLED, message, bytesDownloaded, totalBytes,
                null, null, null);
    }

    public Type getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public long getBytesDownloaded() {
        return bytesDownloaded;
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public String getEtag() {
        return etag;
    }

    public String getLastModified() {
        return lastModified;
    }

    public String getLocalPath() {
        return localPath;
    }

    /** 是否可以重试。 */
    public boolean isRetryable() {
        return type == Type.RETRYABLE_ERROR;
    }
}
