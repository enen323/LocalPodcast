package com.localpodcast.core.model;

import com.localpodcast.core.common.error.ErrorType;

/**
 * 订阅源健康检查：把底层错误归一为诊断类别与连续失败状态。
 *
 * <p>连续失败 ≥ 3 次标为 {@link Status#BROKEN}，1~2 次为 {@link Status#DEGRADED}；
 * 成功时清零失败次数并回到 {@link Status#HEALTHY}。
 */
public final class FeedHealth {

    /** 连续失败达到该次数即判定为失效。 */
    public static final int BROKEN_THRESHOLD = 3;

    public enum Status {
        HEALTHY,
        DEGRADED,
        BROKEN
    }

    /** 面向用户的诊断类别。 */
    public enum ErrorCategory {
        INVALID,
        TIMEOUT,
        MALFORMED,
        SERVER_ERROR,
        NETWORK_ERROR,
        UNKNOWN
    }

    private FeedHealth() {
    }

    /** 根据错误类型与 HTTP 状态码映射诊断类别。 */
    public static ErrorCategory categorize(ErrorType type, int httpCode) {
        if (type == ErrorType.PARSE) {
            return ErrorCategory.MALFORMED;
        }
        if (type == ErrorType.NOT_FOUND || httpCode == 404 || httpCode == 410) {
            return ErrorCategory.INVALID;
        }
        if (type == ErrorType.TIMEOUT || type == ErrorType.NETWORK || type == ErrorType.IO
                || httpCode == 408) {
            return ErrorCategory.TIMEOUT;
        }
        if (type == ErrorType.HTTP && httpCode >= 500 && httpCode < 600) {
            return ErrorCategory.SERVER_ERROR;
        }
        return ErrorCategory.UNKNOWN;
    }

    /** 解析失败对应的诊断类别。 */
    public static ErrorCategory parseError() {
        return ErrorCategory.MALFORMED;
    }

    /** 连续失败次数对应的健康状态。 */
    public static Status statusOf(int consecutiveFailures) {
        if (consecutiveFailures >= BROKEN_THRESHOLD) {
            return Status.BROKEN;
        }
        return consecutiveFailures > 0 ? Status.DEGRADED : Status.HEALTHY;
    }

    /** 诊断类别的可读文案。 */
    public static String label(ErrorCategory category) {
        if (category == null) {
            return "";
        }
        switch (category) {
            case INVALID:
                return "订阅源失效（404/410）";
            case TIMEOUT:
                return "连接超时或不可达";
            case MALFORMED:
                return "订阅源格式错误";
            case SERVER_ERROR:
                return "服务端错误（5xx）";
            case NETWORK_ERROR:
                return "网络不可用";
            default:
                return "未知错误";
        }
    }
}
