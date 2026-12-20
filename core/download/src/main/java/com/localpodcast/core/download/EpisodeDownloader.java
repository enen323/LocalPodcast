package com.localpodcast.core.download;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.Locale;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * 断点续传下载器。
 *
 * <p>续传规则：
 * <ul>
 *   <li>已有分片时按分片大小发送 {@code Range: bytes=N-}；</li>
 *   <li>服务器返回 206 时从 N 续写，进度不回退；</li>
 *   <li>服务器忽略 Range 返回 200 时丢弃旧分片从头下载，不损坏文件；</li>
 *   <li>续传过程中 ETag / Last-Modified 变化时丢弃旧分片重新下载；</li>
 *   <li>完成后校验文件长度并原子重命名为最终文件。</li>
 * </ul>
 */
public final class EpisodeDownloader {

    /** 读写缓冲区大小。 */
    public static final int BUFFER_SIZE = 32 * 1024;

    /** 进度回报的最小间隔（字节）。 */
    public static final long PROGRESS_STEP = 64 * 1024L;

    /** 下载进度回调。 */
    public interface ProgressListener {

        /**
         * 下载进度更新。
         *
         * @param bytesDownloaded 已下载字节数
         * @param totalBytes      总字节数，未知时为 0
         * @param etag            服务器返回的 ETag
         * @param lastModified    服务器返回的 Last-Modified
         */
        void onProgress(long bytesDownloaded, long totalBytes, String etag, String lastModified);
    }

    /** 取消信号：返回 true 时立即停止写入并保留已下载字节。 */
    public interface Cancellation {

        /** 是否已被取消（暂停或删除）。 */
        boolean isCancelled();
    }

    private final OkHttpClient client;

    public EpisodeDownloader(OkHttpClient client) {
        this.client = client;
    }

    /**
     * 执行一次下载。
     *
     * @param url                媒体地址
     * @param partFile           分片文件
     * @param finalFile          最终文件
     * @param knownEtag          上次记录的 ETag，可为 null
     * @param knownLastModified  上次记录的 Last-Modified，可为 null
     * @param expectedTotalBytes 预期的总字节数，未知时为 0
     * @param listener           进度回调，可为 null
     * @param cancellation       取消信号，可为 null
     */
    public DownloadOutcome download(String url, File partFile, File finalFile,
                                    String knownEtag, String knownLastModified,
                                    long expectedTotalBytes, ProgressListener listener,
                                    Cancellation cancellation) {
        if (url == null || url.trim().isEmpty()) {
            return DownloadOutcome.permanent("下载地址为空", 0L, 0L);
        }
        File parent = partFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return DownloadOutcome.retryable("无法创建下载目录", 0L, 0L);
        }

        boolean restartRequested = false;
        for (int attempt = 1; attempt <= 2; attempt++) {
            long offset = partFile.exists() ? partFile.length() : 0L;
            Request.Builder builder = new Request.Builder().url(url).get();
            if (offset > 0L && !restartRequested) {
                builder.header("Range", "bytes=" + offset + "-");
            }
            Response response;
            try {
                response = client.newCall(builder.build()).execute();
            } catch (IOException e) {
                return DownloadOutcome.retryable("网络错误：" + messageOf(e), offset, expectedTotalBytes);
            } catch (RuntimeException e) {
                return DownloadOutcome.retryable("网络异常：" + messageOf(e), offset, expectedTotalBytes);
            }

            try {
                int code = response.code();
                if (code == 416) {
                    // 请求范围不可满足：分片已完整时视为完成，否则丢弃分片重来。
                    if (offset > 0L && expectedTotalBytes > 0L && offset == expectedTotalBytes) {
                        return complete(partFile, finalFile, offset, offset,
                                response.header("ETag"), response.header("Last-Modified"), listener);
                    }
                    if (attempt == 1) {
                        truncate(partFile);
                        continue;
                    }
                    return DownloadOutcome.permanent("服务器拒绝了续传请求（HTTP 416）", 0L, 0L);
                }
                if (code == 408 || code == 429 || (code >= 500 && code < 600)) {
                    return DownloadOutcome.retryable("服务器暂时不可用（HTTP " + code + "）",
                            offset, expectedTotalBytes);
                }
                if (!response.isSuccessful()) {
                    return DownloadOutcome.permanent("下载失败（HTTP " + code + "）", offset, 0L);
                }

                String etag = response.header("ETag");
                String lastModified = response.header("Last-Modified");
                boolean partial = code == 206;

                if (offset > 0L && !partial) {
                    // 服务器忽略 Range：丢弃旧分片，用当前响应从头写入。
                    truncate(partFile);
                    offset = 0L;
                } else if (offset > 0L && partial
                        && validatorChanged(knownEtag, knownLastModified, etag, lastModified)) {
                    // 校验器变化：旧分片失效，需要重新发起不带 Range 的请求。
                    if (attempt == 1) {
                        truncate(partFile);
                        restartRequested = true;
                        continue;
                    }
                    return DownloadOutcome.retryable("服务器文件已变化，请重新下载", 0L, expectedTotalBytes);
                }

                long totalBytes = resolveTotalBytes(response, offset, expectedTotalBytes);
                DownloadOutcome outcome = writeBody(response, partFile, offset, totalBytes, etag,
                        lastModified, listener, cancellation);
                if (outcome != null) {
                    return outcome;
                }
                long written = partFile.length();
                if (totalBytes > 0L && written != totalBytes) {
                    return DownloadOutcome.retryable("文件大小校验失败（应为 " + totalBytes
                            + " 字节，实际 " + written + " 字节）", written, totalBytes);
                }
                return complete(partFile, finalFile, written, totalBytes > 0L ? totalBytes : written,
                        etag, lastModified, listener);
            } finally {
                response.close();
            }
        }
        return DownloadOutcome.retryable("下载未完成", 0L, expectedTotalBytes);
    }

    /**
     * 写入响应体。
     *
     * @return 写入失败或被取消时返回结果，全部写入成功时返回 null
     */
    private DownloadOutcome writeBody(Response response, File partFile, long offset, long totalBytes,
                                       String etag, String lastModified, ProgressListener listener,
                                       Cancellation cancellation) {
        ResponseBody body = response.body();
        if (body == null) {
            return DownloadOutcome.retryable("服务器返回空响应", offset, totalBytes);
        }
        RandomAccessFile file = null;
        try {
            file = new RandomAccessFile(partFile, "rw");
            file.setLength(offset);
            file.seek(offset);
            long written = offset;
            long reported = offset;
            byte[] buffer = new byte[BUFFER_SIZE];
            try (InputStream input = body.byteStream()) {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (cancellation != null && cancellation.isCancelled()) {
                        return DownloadOutcome.cancelled("下载已暂停", written, totalBytes);
                    }
                    file.write(buffer, 0, read);
                    written += read;
                    if (listener != null && written - reported >= PROGRESS_STEP) {
                        reported = written;
                        listener.onProgress(written, totalBytes, etag, lastModified);
                    }
                }
            }
            if (cancellation != null && cancellation.isCancelled()) {
                return DownloadOutcome.cancelled("下载已暂停", written, totalBytes);
            }
            if (listener != null) {
                listener.onProgress(written, totalBytes, etag, lastModified);
            }
            return null;
        } catch (IOException e) {
            return DownloadOutcome.retryable("写入下载文件失败：" + messageOf(e), 0L, totalBytes);
        } finally {
            if (file != null) {
                try {
                    file.close();
                } catch (IOException ignored) {
                    // 关闭失败不影响已写入的字节
                }
            }
        }
    }

    /** 完成后原子重命名为最终文件。 */
    private DownloadOutcome complete(File partFile, File finalFile, long bytes, long totalBytes,
                                     String etag, String lastModified, ProgressListener listener) {
        if (finalFile.exists() && !finalFile.delete()) {
            return DownloadOutcome.retryable("无法覆盖已存在的下载文件", bytes, totalBytes);
        }
        if (!partFile.renameTo(finalFile)) {
            return DownloadOutcome.retryable("下载文件重命名失败", bytes, totalBytes);
        }
        if (listener != null) {
            listener.onProgress(bytes, totalBytes > 0L ? totalBytes : bytes, etag, lastModified);
        }
        return DownloadOutcome.completed(finalFile.getAbsolutePath(), bytes, etag, lastModified);
    }

    /** 截断分片文件（丢弃旧分片）。 */
    private static void truncate(File partFile) {
        try {
            RandomAccessFile file = new RandomAccessFile(partFile, "rw");
            try {
                file.setLength(0L);
            } finally {
                file.close();
            }
        } catch (IOException ignored) {
            // 无法截断时后续写入会覆盖开头内容
        }
    }

    /** 计算总字节数。 */
    static long resolveTotalBytes(Response response, long offset, long expectedTotalBytes) {
        long fromRange = totalFromContentRange(response.header("Content-Range"));
        if (fromRange > 0L) {
            return fromRange;
        }
        ResponseBody body = response.body();
        long contentLength = body == null ? -1L : body.contentLength();
        if (contentLength >= 0L) {
            return offset + contentLength;
        }
        return expectedTotalBytes;
    }

    /** 从 Content-Range 中解析总长度。 */
    static long totalFromContentRange(String contentRange) {
        if (contentRange == null) {
            return -1L;
        }
        int slash = contentRange.lastIndexOf('/');
        if (slash < 0 || slash == contentRange.length() - 1) {
            return -1L;
        }
        String total = contentRange.substring(slash + 1).trim();
        if ("*".equals(total)) {
            return -1L;
        }
        try {
            return Long.parseLong(total);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /** 从 Content-Range 中解析起始偏移。 */
    static long startFromContentRange(String contentRange) {
        if (contentRange == null) {
            return -1L;
        }
        String value = contentRange.trim();
        int space = value.indexOf(' ');
        if (space >= 0) {
            value = value.substring(space + 1);
        }
        int dash = value.indexOf('-');
        if (dash <= 0) {
            return -1L;
        }
        try {
            return Long.parseLong(value.substring(0, dash).trim());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /**
     * 校验器是否发生变化：ETag 或 Last-Modified 与上次记录不一致时旧分片失效。
     */
    static boolean validatorChanged(String knownEtag, String knownLastModified, String etag,
                                    String lastModified) {
        if (!isEmpty(knownEtag) && !isEmpty(etag)
                && !knownEtag.trim().equals(etag.trim())) {
            return true;
        }
        return !isEmpty(knownLastModified) && !isEmpty(lastModified)
                && !knownLastModified.trim().equals(lastModified.trim());
    }

    private static boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String messageOf(Throwable error) {
        if (error == null) {
            return "未知错误";
        }
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName() : message;
    }

    /** 便于测试：暴露响应码判断。 */
    static boolean isRetryableStatus(int code) {
        return code == 408 || code == 429 || (code >= 500 && code < 600);
    }

    /** 便于测试：把状态码转成可读描述。 */
    static String describeStatus(int code) {
        return String.format(Locale.ROOT, "HTTP %d", code);
    }
}
