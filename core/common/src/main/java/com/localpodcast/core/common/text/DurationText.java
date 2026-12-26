package com.localpodcast.core.common.text;

import java.util.Locale;

/**
 * 时长与文件大小的展示格式化。
 */
public final class DurationText {

    private DurationText() {
    }

    /**
     * 短格式时长：{@code 1:02:03} 或 {@code 02:03}。
     *
     * @param durationMs 时长（毫秒），可为 null
     * @return 格式化结果，未知时长返回空字符串
     */
    public static String formatShort(Long durationMs) {
        if (durationMs == null || durationMs < 0L) {
            return "";
        }
        long totalSeconds = durationMs / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    /**
     * 长格式时长：{@code 1 小时 2 分钟}。
     */
    public static String formatLong(Long durationMs) {
        if (durationMs == null || durationMs < 0L) {
            return "";
        }
        long totalSeconds = durationMs / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d 小时 %d 分钟", hours, minutes);
        }
        if (minutes > 0L) {
            return String.format(Locale.ROOT, "%d 分钟", minutes);
        }
        return String.format(Locale.ROOT, "%d 秒", totalSeconds);
    }

    /**
     * 文件大小：{@code 12.3 MB}。
     */
    public static String formatSize(Long bytes) {
        if (bytes == null || bytes < 0L) {
            return "";
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double kilobytes = bytes / 1024.0d;
        if (kilobytes < 1024.0d) {
            return String.format(Locale.ROOT, "%.1f KB", kilobytes);
        }
        double megabytes = kilobytes / 1024.0d;
        if (megabytes < 1024.0d) {
            return String.format(Locale.ROOT, "%.1f MB", megabytes);
        }
        return String.format(Locale.ROOT, "%.1f GB", megabytes / 1024.0d);
    }
}
