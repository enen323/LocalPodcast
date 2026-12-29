package com.localpodcast.core.model;

/**
 * 播放场景预设。
 *
 * <p>场景作为叠加在全局播放增强之上的预设层：启用场景时用场景预设覆盖全局增强，
 * 每订阅覆盖仍然优先；关闭场景（{@link #NONE}）后自动回落到全局与每订阅设置。
 * 睡前场景会附加启动 30 分钟睡眠定时。
 */
public enum PlaybackScene {

    /** 关闭场景。 */
    NONE(null, SleepTimerOption.OFF),

    /** 通勤：略高倍速、跳过片头片尾与静音、轻度音量增强。 */
    COMMUTE(new PlaybackEnhancements(1.25f, 15_000, 10_000, true, 3, 5_000),
            SleepTimerOption.OFF),

    /** 睡前：保持原速、不增强，进入时启动 30 分钟睡眠定时。 */
    BEDSIDE(new PlaybackEnhancements(1.0f, 0, 0, false, 0, 0),
            SleepTimerOption.MINUTES_30),

    /** 运动：较高倍速、更多跳过、较强音量增强。 */
    WORKOUT(new PlaybackEnhancements(1.5f, 30_000, 15_000, true, 6, 0),
            SleepTimerOption.OFF);

    private final PlaybackEnhancements preset;
    private final SleepTimerOption sleepTimerOnEnter;

    PlaybackScene(PlaybackEnhancements preset, SleepTimerOption sleepTimerOnEnter) {
        this.preset = preset;
        this.sleepTimerOnEnter = sleepTimerOnEnter;
    }

    /** 场景预设的播放增强；关闭场景时为 {@code null}。 */
    public PlaybackEnhancements getEnhancements() {
        return preset;
    }

    /** 进入场景时自动启动的睡眠定时；没有则为 {@link SleepTimerOption#OFF}。 */
    public SleepTimerOption getSleepTimerOnEnter() {
        return sleepTimerOnEnter;
    }

    /** 是否为已启用场景（非关闭）。 */
    public boolean isActive() {
        return this != NONE;
    }

    /** 安全解析持久化值；未知或空值回落到关闭场景。 */
    public static PlaybackScene fromName(String name) {
        if (name == null) {
            return NONE;
        }
        try {
            return PlaybackScene.valueOf(name);
        } catch (IllegalArgumentException e) {
            return NONE;
        }
    }

    /** 规范化场景；null 视为关闭。 */
    public static PlaybackScene normalize(PlaybackScene scene) {
        return scene == null ? NONE : scene;
    }
}
