package com.localpodcast.core.playback;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

import okhttp3.OkHttpClient;

/**
 * 播放服务：承载播放器与媒体会话，并负责后台与系统集成。
 *
 * <p>服务持有 ExoPlayer 与 {@link MediaSession}，播放核心逻辑集中在
 * {@link PlaybackController} 中；界面通过该控制器读写状态，保证迷你播放条与
 * 全屏播放器看到同一份状态。服务重建时会恢复上次播放的剧集与进度。
 *
 * <p>后台与系统集成（计划书 M4）：
 * <ul>
 *   <li>前台服务类型 {@code mediaPlayback}，播放期间常驻媒体通知；</li>
 *   <li>通知展示标题、订阅名、封面、进度，并提供上一条 / 播放暂停 / 下一条；</li>
 *   <li>MediaStyle 通知让锁屏与系统媒体控件可以直接控制播放；</li>
 *   <li>耳机断开（becoming noisy）时立即暂停且不自动恢复；</li>
 *   <li>从最近任务划掉 App 时保存进度、停止播放并退出前台。</li>
 * </ul>
 */
@AndroidEntryPoint
public class PlaybackService extends MediaSessionService {

    /** 点击通知后回到播放器的 Intent 标记。 */
    public static final String EXTRA_OPEN_PLAYER = "com.localpodcast.extra.OPEN_PLAYER";

    @Inject
    PlaybackController controller;

    @Inject
    OkHttpClient okHttpClient;

    private ExoPlayerGateway gateway;
    private MediaSession mediaSession;
    private HttpBitmapLoader bitmapLoader;
    private BecomingNoisyReceiver noisyReceiver;

    @OptIn(markerClass = UnstableApi.class)
    @Override
    public void onCreate() {
        super.onCreate();
        bitmapLoader = new HttpBitmapLoader(okHttpClient);
        setMediaNotificationProvider(new PlaybackNotificationProvider(this, bitmapLoader));
        // 停止或清空播放后移除通知并退出前台；暂停时保留可划除的通知。
        setShowNotificationForIdlePlayer(SHOW_NOTIFICATION_FOR_IDLE_PLAYER_NEVER);
        gateway = new ExoPlayerGateway(this, okHttpClient);
        controller.attachPlayer(gateway);
        mediaSession = new MediaSession.Builder(this, gateway.getPlayer())
                .setSessionActivity(buildSessionActivity())
                .build();
        noisyReceiver = new BecomingNoisyReceiver(() -> controller.pauseForBecomingNoisy());
        noisyReceiver.register(this);
        // 服务重建（进程重启后重新创建）时恢复上次播放的剧集与进度。
        controller.restoreSession();
    }

    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public void onTaskRemoved(@Nullable Intent rootIntent) {
        // 划掉任务：立即保存进度并停止播放，退出前台并移除通知。
        controller.flushProgress();
        controller.stopPlayback();
        stopForeground(STOP_FOREGROUND_REMOVE);
        NotificationManager notificationManager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.cancel(PlaybackNotificationProvider.NOTIFICATION_ID);
        }
        stopSelf();
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        controller.detachPlayer();
        if (noisyReceiver != null) {
            noisyReceiver.unregister(this);
            noisyReceiver = null;
        }
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (gateway != null) {
            gateway.release();
            gateway = null;
        }
        if (bitmapLoader != null) {
            bitmapLoader.release();
            bitmapLoader = null;
        }
        super.onDestroy();
    }

    /**
     * 构建“回到播放器”的 PendingIntent。
     *
     * <p>点击通知后回到应用并打开播放器页；具体剧集由界面在恢复时读取当前播放状态，
     * 因此通知内容不会过期。
     */
    private PendingIntent buildSessionActivity() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (intent == null) {
            intent = new Intent(getPackageName());
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(EXTRA_OPEN_PLAYER, true);
        return PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

}
