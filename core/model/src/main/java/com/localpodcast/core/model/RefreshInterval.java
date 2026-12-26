package com.localpodcast.core.model;

/**
 * 后台定时刷新间隔。
 *
 * <p>对应设置项“后台自动刷新间隔”，默认 12 小时，可选 6/12/24 小时或关闭。
 */
public enum RefreshInterval {

    /** 关闭后台定时刷新。 */
    DISABLED(0),

    /** 每 6 小时刷新一次。 */
    EVERY_6_HOURS(6),

    /** 每 12 小时刷新一次（默认）。 */
    EVERY_12_HOURS(12),

    /** 每 24 小时刷新一次。 */
    EVERY_24_HOURS(24);

    /** 默认间隔。 */
    public static final RefreshInterval DEFAULT = EVERY_12_HOURS;

    private final int hours;

    RefreshInterval(int hours) {
        this.hours = hours;
    }

    /** 间隔小时数，{@link #DISABLED} 为 0。 */
    public int getHours() {
        return hours;
    }

    /** 是否启用定时刷新。 */
    public boolean isEnabled() {
        return this != DISABLED;
    }

    /**
     * 按小时数还原间隔；未知取值回退到默认值。
     */
    public static RefreshInterval fromHours(int hours) {
        for (RefreshInterval value : values()) {
            if (value.hours == hours) {
                return value;
            }
        }
        return DEFAULT;
    }
}
