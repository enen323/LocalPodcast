package com.localpodcast.core.model;

import com.localpodcast.core.common.error.ErrorType;

/**
 * 订阅源网络请求结果。
 *
 * <p>区分三种情况：{@link Status#SUCCESS}（HTTP 200，带响应体与校验头）、
 * {@link Status#NOT_MODIFIED}（HTTP 304，内容未变化）、{@link Status#ERROR}（HTTP 错误 / 超时 / IO 错误）。
 */
public final class FetchResult {

    /** 请求状态。 */
    public enum Status {
        /** 200，拿到新内容。 */
        SUCCESS,
        /** 304，内容未变化。 */
        NOT_MODIFIED,
        /** 请求失败。 */
        ERROR
    }

    private final Status status;
    private final int httpCode;
    private final byte[] body;
    private final String etag;
    private final String lastModified;
    private final ErrorType errorType;
    private final String errorMessage;
    private final boolean retryable;

    private FetchResult(Status status, int httpCode, byte[] body, String etag, String lastModified,
                        ErrorType errorType, String errorMessage, boolean retryable) {
        this.status = status;
        this.httpCode = httpCode;
        this.body = body;
        this.etag = etag;
        this.lastModified = lastModified;
        this.errorType = errorType;
        this.errorMessage = errorMessage;
        this.retryable = retryable;
    }

    /** 200 成功。 */
    public static FetchResult success(byte[] body, String etag, String lastModified, int httpCode) {
        return new FetchResult(Status.SUCCESS, httpCode, body == null ? new byte[0] : body,
                etag, lastModified, null, null, false);
    }

    /** 304 未修改。 */
    public static FetchResult notModified(int httpCode) {
        return new FetchResult(Status.NOT_MODIFIED, httpCode, new byte[0], null, null, null, null, false);
    }

    /** 请求失败。 */
    public static FetchResult error(ErrorType errorType, String errorMessage, int httpCode, boolean retryable) {
        return new FetchResult(Status.ERROR, httpCode, new byte[0], null, null,
                errorType, errorMessage, retryable);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public boolean isNotModified() {
        return status == Status.NOT_MODIFIED;
    }

    public boolean isError() {
        return status == Status.ERROR;
    }

    /** HTTP 状态码，失败时可能为 0。 */
    public int getHttpCode() {
        return httpCode;
    }

    /** 响应体字节。 */
    public byte[] getBody() {
        return body;
    }

    /** 响应 ETag。 */
    public String getEtag() {
        return etag;
    }

    /** 响应 Last-Modified。 */
    public String getLastModified() {
        return lastModified;
    }

    /** 失败类型。 */
    public ErrorType getErrorType() {
        return errorType;
    }

    /** 可直接展示给用户的错误信息。 */
    public String getErrorMessage() {
        return errorMessage;
    }

    /** 是否值得重试。 */
    public boolean isRetryable() {
        return retryable;
    }
}
