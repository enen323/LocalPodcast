package com.localpodcast.core.model;

/**
 * 播放错误：可读原因 + 是否可重试。
 */
public final class PlaybackError {

    /** 错误类别。 */
    public enum Kind {
        /** 资源不存在（HTTP 404）。 */
        NOT_FOUND,
        /** 网络超时。 */
        TIMEOUT,
        /** 解码失败。 */
        DECODE,
        /** 其他网络错误。 */
        NETWORK,
        /** 未知错误。 */
        UNKNOWN
    }

    private final Kind kind;
    private final String message;
    private final boolean retryable;

    public PlaybackError(Kind kind, String message, boolean retryable) {
        this.kind = kind == null ? Kind.UNKNOWN : kind;
        this.message = message == null ? "" : message;
        this.retryable = retryable;
    }

    /** 错误类别。 */
    public Kind getKind() {
        return kind;
    }

    /** 可读错误原因。 */
    public String getMessage() {
        return message;
    }

    /** 是否可通过重试恢复。 */
    public boolean isRetryable() {
        return retryable;
    }
}
