package com.localpodcast.core.playback;

import android.content.Intent;

import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.localpodcast.core.model.PlaybackState;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

import okhttp3.OkHttpClient;

/**
 * 播放服务：承载播放器与媒体会话。
 *
 * <p>服务持有 ExoPlayer 与 {@link MediaSession}，播放核心逻辑集中在
 * {@link PlaybackController} 中；界面通过该控制器读写状态，保证迷你播放条与
 * 全屏播放器看到同一份状态。服务重建时会恢复上次播放的剧集与进度。
 *
 * <p>媒体通知由 Media3 默认通知提供器生成，保证播放期间服务运行在前台；
 * 通知样式、锁屏控制、音频焦点等后台集成在后续迭代中继续完善。
 */
@AndroidEntryPoint
public class PlaybackService extends MediaSessionService {

    @Inject
    PlaybackController controller;

    @Inject
    OkHttpClient okHttpClient;

    private ExoPlayerGateway gateway;
    private MediaSession mediaSession;

    @Override
    public void onCreate() {
        super.onCreate();
        gateway = new ExoPlayerGateway(this, okHttpClient);
        controller.attachPlayer(gateway);
        mediaSession = new MediaSession.Builder(this, gateway.getPlayer()).build();
        // 服务重建（进程重启后重新创建）时恢复上次播放的剧集与进度。
        controller.restoreSession();
    }

    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // 划掉任务：立即保存进度并停止播放。
        controller.flushProgress();
        controller.stopPlayback();
        stopSelf();
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        controller.detachPlayer();
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (gateway != null) {
            gateway.release();
            gateway = null;
        }
        super.onDestroy();
    }
}
