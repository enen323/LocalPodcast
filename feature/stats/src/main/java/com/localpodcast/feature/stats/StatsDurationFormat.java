package com.localpodcast.feature.stats;

import android.content.Context;

/**
 * 收听时长的展示格式化。
 *
 * <p>口径：不足 1 分钟按 0 分钟展示；不足 1 小时显示分钟，超过 1 小时显示"小时 + 分钟"。
 */
public final class StatsDurationFormat {

    private StatsDurationFormat() {
    }

    /**
     * 格式化收听时长。
     *
     * @param context    上下文
     * @param durationMs 时长（毫秒）
     * @return 例如 {@code 1 小时 05 分}、{@code 45 分钟}、{@code 0 分钟}
     */
    public static String format(Context context, long durationMs) {
        if (context == null) {
            return "";
        }
        if (durationMs <= 0L) {
            return context.getString(R.string.feature_stats_duration_minutes, 0);
        }
        long totalMinutes = durationMs / 60_000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0L) {
            return context.getString(R.string.feature_stats_duration_hours_minutes, hours, minutes);
        }
        return context.getString(R.string.feature_stats_duration_minutes, minutes);
    }
}
