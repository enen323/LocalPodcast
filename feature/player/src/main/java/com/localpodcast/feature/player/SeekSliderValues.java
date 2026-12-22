package com.localpodcast.feature.player;

/**
 * 进度滑块取值换算。
 *
 * <p>滑块在 XML 中声明 {@code stepSize=1}、{@code valueFrom=0}。Material Slider 要求
 * {@code valueTo - valueFrom} 必须是 {@code stepSize} 的整数倍（或 stepSize 为 0），
 * 否则在绘制时抛出 {@code IllegalStateException}。剧集时长换算成秒后往往带小数，
 * 不能直接作为 {@code valueTo}。这里统一把毫秒换算并四舍五入到整数秒，
 * 保证取值始终满足滑块的步长约束。
 */
public final class SeekSliderValues {

    private SeekSliderValues() {
    }

    /**
     * 把毫秒时长换算为滑块上限（整数秒，至少 1 秒）。
     *
     * @param durationMs 时长（毫秒）
     * @return 可直接传给 {@code Slider.setValueTo} 的整数秒上限
     */
    public static float valueTo(long durationMs) {
        long seconds = Math.round(durationMs / 1000.0);
        return (float) Math.max(1L, seconds);
    }

    /**
     * 把毫秒位置换算为滑块当前值（整数秒），并夹紧到 {@link #valueTo(long)} 之内。
     *
     * @param positionMs 位置（毫秒）
     * @param durationMs 时长（毫秒）
     * @return 可直接传给 {@code Slider.setValue} 的整数秒值
     */
    public static float value(long positionMs, long durationMs) {
        float max = valueTo(durationMs);
        float seconds = (float) Math.max(0L, Math.round(positionMs / 1000.0));
        return Math.min(max, seconds);
    }
}
