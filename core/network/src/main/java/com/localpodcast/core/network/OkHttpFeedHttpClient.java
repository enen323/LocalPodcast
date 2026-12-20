package com.localpodcast.core.network;

import com.localpodcast.core.common.concurrent.SingleFlight;
import com.localpodcast.core.common.error.ErrorType;
import com.localpodcast.core.model.FetchResult;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.Locale;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 基于 OkHttp 的订阅源抓取客户端。
 *
 * <p>同一订阅地址的并发请求会被合并为一次真实请求（单飞），其余调用等待同一次结果，
 * 避免重复刷新时对服务端造成额外压力。
 */
public final class OkHttpFeedHttpClient implements FeedHttpClient {

    private final OkHttpClient client;
    private final SingleFlight<String, FetchResult> singleFlight = new SingleFlight<>();

    public OkHttpFeedHttpClient(OkHttpClient client) {
        this.client = client;
    }

    @Override
    public FetchResult fetch(String url, String etag, String lastModified) {
        if (url == null || url.trim().isEmpty()) {
            return FetchResult.error(ErrorType.VALIDATION, "订阅地址为空", 0, false);
        }
        try {
            return singleFlight.run(url, () -> execute(url, etag, lastModified));
        } catch (Exception e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            return FetchResult.error(ErrorType.NETWORK, messageOf(cause), 0, true);
        }
    }

    private FetchResult execute(String url, String etag, String lastModified) {
        Request.Builder builder = new Request.Builder().url(url).get();
        if (etag != null && !etag.trim().isEmpty()) {
            builder.header("If-None-Match", etag);
        }
        if (lastModified != null && !lastModified.trim().isEmpty()) {
            builder.header("If-Modified-Since", lastModified);
        }
        Request request = builder.build();
        try (Response response = client.newCall(request).execute()) {
            int code = response.code();
            if (code == 304) {
                return FetchResult.notModified(code);
            }
            if (!response.isSuccessful()) {
                return FetchResult.error(ErrorType.HTTP, "HTTP " + code, code, isRetryableStatus(code));
            }
            ResponseBody body = response.body();
            byte[] bytes = body == null ? new byte[0] : body.bytes();
            return FetchResult.success(bytes, response.header("ETag"), response.header("Last-Modified"), code);
        } catch (SocketTimeoutException e) {
            return FetchResult.error(ErrorType.TIMEOUT, "请求超时", 0, true);
        } catch (InterruptedIOException e) {
            // OkHttp 的整体调用超时同样抛出 InterruptedIOException
            String message = messageOf(e);
            if (message != null && message.toLowerCase(Locale.ROOT).contains("timeout")) {
                return FetchResult.error(ErrorType.TIMEOUT, "请求超时", 0, true);
            }
            return FetchResult.error(ErrorType.IO, message, 0, true);
        } catch (IOException e) {
            return FetchResult.error(ErrorType.IO, messageOf(e), 0, true);
        } catch (RuntimeException e) {
            return FetchResult.error(ErrorType.NETWORK, messageOf(e), 0, true);
        }
    }

    /** 5xx 与 429 值得重试，4xx 视为永久错误。 */
    private static boolean isRetryableStatus(int code) {
        return code == 408 || code == 429 || (code >= 500 && code < 600);
    }

    private static String messageOf(Throwable error) {
        if (error == null) {
            return "网络错误";
        }
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? error.getClass().getSimpleName() : message;
    }
}
