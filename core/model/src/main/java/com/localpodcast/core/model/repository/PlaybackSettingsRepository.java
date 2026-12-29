package com.localpodcast.core.model.repository;

import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.SleepTimerOption;

/**
 * 播放设置仓库接口（DataStore 持久化）。
 *
 * <p>包含全局播放增强设置、默认倍速与上次选择的睡眠定时选项。
 */
public interface PlaybackSettingsRepository {

    /** 读取全局播放增强设置。 */
    PlaybackEnhancements getEnhancements();

    /** 写入全局播放增强设置。 */
    void setEnhancements(PlaybackEnhancements enhancements);

    /** 读取默认倍速。 */
    float getDefaultSpeed();

    /** 写入默认倍速（越界值会被归一化到受支持档位）。 */
    void setDefaultSpeed(float speed);

    /** 读取上次选择的睡眠定时选项。 */
    SleepTimerOption getSleepTimerOption();

    /** 写入睡眠定时选项。 */
    void setSleepTimerOption(SleepTimerOption option);

    /** 读取当前播放场景；未设置时为 {@link PlaybackScene#NONE}。 */
    PlaybackScene getPlaybackScene();

    /** 写入当前播放场景。 */
    void setPlaybackScene(PlaybackScene scene);
}
