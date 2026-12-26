package com.localpodcast.core.playback;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.MediaSourceType;

import java.io.File;

/**
 * 播放源选择：决定剧集以本地文件、网络流还是 HLS 音频流播放。
 *
 * <p>优先级：已下载的本地文件 &gt; 音频 enclosure &gt; 备用音频源；视频源只识别不播放。
 * 本地文件优先于网络流，保证离线可用；音频 enclosure 始终优先于 {@code alternateUrl}
 * （备用地址按计划承载 HLS 视频流）。
 */
public final class MediaSourceResolver {

    /** HLS 的 MIME 类型。 */
    public static final String MIME_HLS = "application/x-mpegURL";

    /** m3u8 文件后缀。 */
    public static final String HLS_SUFFIX = ".m3u8";

    /**
     * 工具类不允许实例化。
     */
    private MediaSourceResolver() {
    }

    /**
     * 选择播放源。
     *
     * <p>只有本地文件真实存在且可读时才选本地播放；下载记录为已完成但文件已被删除、
     * 或路径不可读时，自动回落到在线 enclosure 流，不让失效的本地路径挡住播放。
     *
     * @param episode        剧集
     * @param localFilePath  已下载完成的本地文件路径；没有时传 null
     */
    public static MediaSourceType resolve(Episode episode, String localFilePath) {
        if (episode == null) {
            return MediaSourceType.UNPLAYABLE;
        }
        if (episode.mediaKind == MediaKind.VIDEO) {
            return MediaSourceType.VIDEO_UNSUPPORTED;
        }
        if (isReadableLocalFile(localFilePath)) {
            return MediaSourceType.LOCAL_FILE;
        }
        String enclosure = trimToNull(episode.enclosureUrl);
        if (enclosure == null) {
            String alternate = usableAlternate(episode);
            if (alternate == null) {
                return MediaSourceType.UNPLAYABLE;
            }
            return isHls(alternate, episode.alternateMimeType)
                    ? MediaSourceType.HLS_STREAM : MediaSourceType.STREAM;
        }
        if (isVideoMime(episode.mimeType)) {
            return MediaSourceType.VIDEO_UNSUPPORTED;
        }
        return isHls(enclosure, episode.mimeType)
                ? MediaSourceType.HLS_STREAM : MediaSourceType.STREAM;
    }

    /**
     * 解析实际播放地址。
     *
     * @return 播放地址；没有可播放地址时返回 null
     */
    public static String resolveUri(Episode episode, MediaSourceType type, String localFilePath) {
        if (episode == null || type == null || !type.isPlayable()) {
            return null;
        }
        if (type == MediaSourceType.LOCAL_FILE) {
            return isReadableLocalFile(localFilePath) ? localFilePath : null;
        }
        String enclosure = trimToNull(episode.enclosureUrl);
        if (enclosure != null && !isVideoMime(episode.mimeType)) {
            return enclosure;
        }
        String alternate = usableAlternate(episode);
        return alternate;
    }

    /**
     * 解析播放使用的 MIME 类型。
     */
    public static String resolveMimeType(Episode episode, MediaSourceType type) {
        return resolveMimeType(episode, type, null);
    }

    /**
     * 解析播放使用的 MIME 类型。
     *
     * <p>本地文件按实际文件名推导 MIME，扩展名未知时返回 null，
     * 由播放器按文件内容自行识别。
     *
     * @param episode        剧集
     * @param type           播放源类型
     * @param localFilePath  已下载完成的本地文件路径；没有时传 null
     */
    public static String resolveMimeType(Episode episode, MediaSourceType type,
                                         String localFilePath) {
        if (type == MediaSourceType.HLS_STREAM) {
            return MIME_HLS;
        }
        if (type == MediaSourceType.LOCAL_FILE) {
            String path = hasText(localFilePath) ? localFilePath : resolveUri(episode, type, null);
            return guessLocalMimeType(path);
        }
        if (episode != null && hasText(episode.mimeType)) {
            return episode.mimeType.trim();
        }
        return null;
    }

    /**
     * 是否为 HLS 音频流地址。
     *
     * <p>依据 MIME 类型（{@code application/x-mpegURL}、{@code application/vnd.apple.mpegurl}）
     * 与 {@code .m3u8} 后缀判定。
     */
    public static boolean isHls(String url, String mimeType) {
        if (hasText(mimeType)) {
            String normalized = mimeType.trim().toLowerCase();
            if (normalized.contains("mpegurl")) {
                return true;
            }
        }
        if (!hasText(url)) {
            return false;
        }
        String lower = url.trim().toLowerCase();
        int query = lower.indexOf('?');
        if (query >= 0) {
            lower = lower.substring(0, query);
        }
        return lower.endsWith(HLS_SUFFIX);
    }

    /** 备用源只在它是音频（或类型未知）时可用；视频备用流不播放。 */
    private static String usableAlternate(Episode episode) {
        String alternate = trimToNull(episode.alternateUrl);
        if (alternate == null) {
            return null;
        }
        if (isVideoMime(episode.alternateMimeType)) {
            return null;
        }
        return alternate;
    }

    /** 是否为视频 MIME。 */
    public static boolean isVideoMime(String mimeType) {
        if (!hasText(mimeType)) {
            return false;
        }
        return mimeType.trim().toLowerCase().startsWith("video/");
    }

    /** 依据本地文件后缀猜测 MIME。 */
    static String guessLocalMimeType(String path) {
        if (!hasText(path)) {
            return null;
        }
        String lower = path.trim().toLowerCase();
        if (lower.endsWith(".mp3")) {
            return "audio/mpeg";
        }
        if (lower.endsWith(".m4a") || lower.endsWith(".mp4")) {
            return "audio/mp4";
        }
        if (lower.endsWith(".ogg") || lower.endsWith(".oga")) {
            return "audio/ogg";
        }
        if (lower.endsWith(".opus")) {
            return "audio/opus";
        }
        if (lower.endsWith(".aac")) {
            return "audio/aac";
        }
        if (lower.endsWith(".wav")) {
            return "audio/wav";
        }
        if (lower.endsWith(".m3u8")) {
            return MIME_HLS;
        }
        return null;
    }

    /** 本地文件是否存在且可读；目录、失效路径和不可读文件都不视为可用。 */
    private static boolean isReadableLocalFile(String path) {
        if (!hasText(path)) {
            return false;
        }
        try {
            File file = new File(path.trim());
            return file.isFile() && file.canRead();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String trimToNull(String value) {
        if (!hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
