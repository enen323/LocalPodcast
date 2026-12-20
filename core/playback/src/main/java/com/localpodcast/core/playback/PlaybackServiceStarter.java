package com.localpodcast.core.playback;

/**
 * 播放服务启动抽象。
 *
 * <p>播放需要前台播放服务承载播放器与媒体会话；抽象成接口便于在测试中替换。
 */
public interface PlaybackServiceStarter {

    /** 启动播放服务；已运行时为空操作。 */
    void start();
}
