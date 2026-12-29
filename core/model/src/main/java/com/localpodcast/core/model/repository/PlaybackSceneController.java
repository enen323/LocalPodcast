package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.PlaybackScene;

/**
 * 播放场景切换入口：供设置页等模块读取与切换场景，不暴露完整播放控制器。
 */
public interface PlaybackSceneController {

    /** 当前播放场景。 */
    LiveData<PlaybackScene> getPlaybackScene();

    /** 切换播放场景。 */
    void setPlaybackScene(PlaybackScene scene);
}
