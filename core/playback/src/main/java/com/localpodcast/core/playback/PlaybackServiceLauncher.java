package com.localpodcast.core.playback;

import android.content.Context;
import android.content.Intent;

/**
 * 播放服务启动器：由界面在用户触发播放时启动前台播放服务。
 *
 * <p>服务创建后会接管播放器与媒体会话，播放核心随后把待播放的剧集交给它。
 */
public final class PlaybackServiceLauncher implements PlaybackServiceStarter {

    private final Context context;

    public PlaybackServiceLauncher(Context context) {
        this.context = context == null ? null : context.getApplicationContext();
    }

    @Override
    public void start() {
        if (context == null) {
            return;
        }
        try {
            Intent intent = new Intent(context, PlaybackService.class);
            context.startService(intent);
        } catch (RuntimeException e) {
            // 后台启动限制等情况下启动失败，播放请求会保留，服务就绪后自动继续。
        }
    }
}
