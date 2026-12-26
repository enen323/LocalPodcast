package com.localpodcast.core.common.error;

/**
 * 带类型与可读信息的错误对象。
 */
public final class AppError {

    private final ErrorType type;
    private final String message;
    private final boolean retryable;
    private final int httpCode;

    public AppError(ErrorType type, String message, boolean retryable, int httpCode) {
        this.type = type == null ? ErrorType.UNKNOWN : type;
        this.message = message == null ? "" : message;
        this.retryable = retryable;
        this.httpCode = httpCode;
    }

    /** 错误类型。 */
    public ErrorType getType() {
        return type;
    }

    /** 可直接展示给用户的错误信息。 */
    public String getMessage() {
        return message;
    }

    /** 是否建议重试。 */
    public boolean isRetryable() {
        return retryable;
    }

    /** HTTP 状态码，非 HTTP 错误为 0。 */
    public int getHttpCode() {
        return httpCode;
    }

    @Override
    public String toString() {
        return type + ": " + message;
    }
}
