package com.localpodcast.core.playback;

import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.HttpDataSource;

import com.localpodcast.core.model.PlaybackError;

/**
 * 媒体错误映射：把播放器错误翻译为可读的失败原因。
 *
 * <p>404 归为“资源不存在”，超时归为“网络超时”，解码类错误归为“无法解码”，
 * 其余网络类错误归为“网络错误”；可重试的错误带有可重试标记，界面据此提供重试入口。
 */
public final class PlaybackErrorMapper {

    private PlaybackErrorMapper() {
    }

    /** 映射播放器异常。 */
    public static PlaybackError map(PlaybackException exception) {
        if (exception == null) {
            return new PlaybackError(PlaybackError.Kind.UNKNOWN, "播放失败，请重试", true);
        }
        return map(exception.errorCode, exception);
    }

    /**
     * 按错误码与原因映射。
     *
     * @param errorCode Media3 错误码
     * @param cause     原始异常，可为 null
     */
    public static PlaybackError map(int errorCode, Throwable cause) {
        if (errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
            int status = extractHttpStatus(cause);
            if (status == 404) {
                return new PlaybackError(PlaybackError.Kind.NOT_FOUND,
                        "音频地址已失效（404），请重试或改用其他源", true);
            }
            if (status > 0) {
                return new PlaybackError(PlaybackError.Kind.NETWORK,
                        "服务器返回错误（HTTP " + status + "），请稍后重试", true);
            }
            return new PlaybackError(PlaybackError.Kind.NETWORK, "音频地址请求失败，请重试", true);
        }
        if (errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) {
            return new PlaybackError(PlaybackError.Kind.NOT_FOUND, "本地音频文件不存在", false);
        }
        if (errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                || errorCode == PlaybackException.ERROR_CODE_TIMEOUT) {
            return new PlaybackError(PlaybackError.Kind.TIMEOUT, "网络超时，请重试", true);
        }
        if (errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                || errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED
                || errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                || errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES
                || errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
                || errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED) {
            return new PlaybackError(PlaybackError.Kind.DECODE, "无法解码该音频，请重试", true);
        }
        if (errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                || errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION) {
            return new PlaybackError(PlaybackError.Kind.NETWORK, "网络连接失败，请检查网络后重试", true);
        }
        if (errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE) {
            return new PlaybackError(PlaybackError.Kind.DECODE, "音频格式不受支持", false);
        }
        String message = cause == null ? null : cause.getMessage();
        return new PlaybackError(PlaybackError.Kind.UNKNOWN,
                message == null || message.trim().isEmpty() ? "播放失败，请重试" : message, true);
    }

    /** 从异常链中提取 HTTP 状态码。 */
    static int extractHttpStatus(Throwable cause) {
        Throwable current = cause;
        int depth = 0;
        while (current != null && depth < 8) {
            if (current instanceof HttpDataSource.InvalidResponseCodeException) {
                return ((HttpDataSource.InvalidResponseCodeException) current).responseCode;
            }
            current = current.getCause();
            depth++;
        }
        return 0;
    }
}
