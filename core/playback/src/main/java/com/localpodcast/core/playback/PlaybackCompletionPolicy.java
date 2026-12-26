package com.localpodcast.core.playback;

import com.localpodcast.core.model.PlaybackProgress;

/**
 * 完成判定与续播位置计算。
 *
 * <p>播放位置达到时长的 95% 或剩余不超过 30 秒即视为已完成；
 * 已完成的剧集再次手动播放时从 0 开始，但进度记录仍保持已完成。
 */
public final class PlaybackCompletionPolicy {

    /** 完成阈值比例：95%。 */
    public static final double COMPLETION_RATIO = 0.95d;

    /** 剩余时长阈值：30 秒。 */
    public static final long REMAINING_THRESHOLD_MS = 30_000L;

    private PlaybackCompletionPolicy() {
    }

    /**
     * 是否已完成。
     *
     * @param positionMs 当前播放位置
     * @param durationMs 媒体总时长；未知或非正数时返回 false
     */
    public static boolean isCompleted(long positionMs, long durationMs) {
        if (durationMs <= 0L) {
            return false;
        }
        if (positionMs >= durationMs) {
            return true;
        }
        long remaining = durationMs - positionMs;
        if (remaining <= REMAINING_THRESHOLD_MS) {
            return true;
        }
        return (double) positionMs >= (double) durationMs * COMPLETION_RATIO;
    }

    /**
     * 续播位置：已完成的剧集从 0 开始，其余从上次位置继续。
     */
    public static long resumePositionMs(PlaybackProgress progress) {
        if (progress == null) {
            return 0L;
        }
        if (progress.completed) {
            return 0L;
        }
        return Math.max(0L, progress.positionMs);
    }
}
