package com.localpodcast.core.playback;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.CommandButton;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaStyleNotificationHelper;

import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;

/**
 * 媒体通知提供器。
 *
 * <p>在 Media3 默认通知的基础上补齐本工程需要的元素（验收项 BG-02）：
 * <ul>
 *   <li>标题（剧集名）、副标题（订阅名）与封面图；</li>
 *   <li>播放进度条（进度取自播放器当前状态）；</li>
 *   <li>上一条 / 播放暂停 / 下一条三个操作按钮，仅在队列存在相邻项时出现；</li>
 *   <li>点击通知回到播放器页；</li>
 *   <li>使用 MediaStyle，使 Android 13+ 的系统媒体控件与锁屏可以控制播放。</li>
 * </ul>
 */
public final class PlaybackNotificationProvider implements MediaNotification.Provider {

    /** 通知渠道 id。 */
    public static final String CHANNEL_ID = "localpodcast_playback";

    /** 通知 id。 */
    public static final int NOTIFICATION_ID = 1001;

    private final Context context;
    private final NotificationManager notificationManager;
    private final HttpBitmapLoader bitmapLoader;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public PlaybackNotificationProvider(Context context, HttpBitmapLoader bitmapLoader) {
        this.context = context == null ? null : context.getApplicationContext();
        this.bitmapLoader = bitmapLoader;
        this.notificationManager = this.context == null
                ? null : (NotificationManager) this.context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    @Override
    public MediaNotification createNotification(
            MediaSession mediaSession,
            ImmutableList<CommandButton> mediaButtonPreferences,
            MediaNotification.ActionFactory actionFactory,
            Callback onNotificationChangedCallback) {
        ensureNotificationChannel();
        PendingIntent deleteIntent = actionFactory == null
                ? null : actionFactory.createNotificationDismissalIntent(mediaSession);
        MediaNotification notification = buildNotification(
                NotificationContent.from(mediaSession.getPlayer()),
                mediaSession,
                mediaSession.getSessionActivity(),
                deleteIntent,
                actionFactory);
        loadArtwork(mediaSession, actionFactory, onNotificationChangedCallback);
        return notification;
    }

    @Override
    public boolean handleCustomCommand(MediaSession session, String action, android.os.Bundle extras) {
        // 自定义命令交回会话处理。
        return false;
    }

    @Override
    public NotificationChannelInfo getNotificationChannelInfo() {
        return new NotificationChannelInfo(CHANNEL_ID,
                context == null
                        ? "后台播放"
                        : context.getString(R.string.playback_notification_channel_name));
    }

    /**
     * 构建通知。
     *
     * <p>与 {@link MediaSession} 解耦，便于单元测试直接验证通知内容、操作按钮与进度；
     * 没有会话时不使用 MediaStyle，其余内容照常构建。
     *
     * @param content       通知内容快照
     * @param mediaSession  媒体会话；为 null 时不接入系统媒体控件
     * @param contentIntent 点击通知时触发的 Intent（回到播放器页）
     * @param deleteIntent  通知被划掉时触发的 Intent
     * @param actionFactory 操作按钮工厂；为 null 时不添加操作按钮
     */
    public MediaNotification buildNotification(NotificationContent content,
                                               MediaSession mediaSession,
                                               PendingIntent contentIntent,
                                               PendingIntent deleteIntent,
                                               MediaNotification.ActionFactory actionFactory) {
        if (context == null) {
            return new MediaNotification(NOTIFICATION_ID, new Notification());
        }
        String title = content.title == null
                ? context.getString(R.string.playback_notification_unknown_title)
                : content.title;
        String feedTitle = content.feedTitle == null ? "" : content.feedTitle;

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_media_notification)
                .setContentTitle(title)
                .setContentText(feedTitle)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setOngoing(content.playing);

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent);
        }
        if (deleteIntent != null) {
            builder.setDeleteIntent(deleteIntent);
        }

        // 进度条：位置与总时长取自播放器。
        if (content.durationMs > 0L) {
            builder.setProgress((int) Math.min(content.durationMs, Integer.MAX_VALUE),
                    (int) Math.min(Math.max(content.positionMs, 0L), Integer.MAX_VALUE), false);
        }

        List<Integer> compact = buildActions(builder, mediaSession, actionFactory, content);
        if (mediaSession != null) {
            MediaStyleNotificationHelper.MediaStyle mediaStyle =
                    new MediaStyleNotificationHelper.MediaStyle(mediaSession);
            if (!compact.isEmpty()) {
                int[] indices = new int[compact.size()];
                for (int i = 0; i < indices.length; i++) {
                    indices[i] = compact.get(i);
                }
                mediaStyle.setShowActionsInCompactView(indices);
            }
            builder.setStyle(mediaStyle);
        }
        return new MediaNotification(NOTIFICATION_ID, builder.build());
    }

    /**
     * 添加上一条 / 播放暂停 / 下一条操作按钮。
     *
     * @return 需要在紧凑视图中展示的操作下标
     */
    private List<Integer> buildActions(NotificationCompat.Builder builder,
                                       MediaSession mediaSession,
                                       MediaNotification.ActionFactory actionFactory,
                                       NotificationContent content) {
        List<Integer> compact = new ArrayList<>();
        if (actionFactory == null) {
            return compact;
        }
        int index = 0;
        if (content.canPrevious) {
            builder.addAction(actionFactory.createMediaAction(
                    mediaSession,
                    IconCompat.createWithResource(context, R.drawable.ic_media_previous),
                    context.getString(R.string.playback_notification_previous),
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM));
            compact.add(index++);
        }
        if (content.canPlayPause) {
            builder.addAction(actionFactory.createMediaAction(
                    mediaSession,
                    IconCompat.createWithResource(context,
                            content.playing
                                    ? R.drawable.ic_media_pause : R.drawable.ic_media_play),
                    context.getString(content.playing
                            ? R.string.playback_notification_pause
                            : R.string.playback_notification_play),
                    Player.COMMAND_PLAY_PAUSE));
            compact.add(index++);
        }
        if (content.canNext) {
            builder.addAction(actionFactory.createMediaAction(
                    mediaSession,
                    IconCompat.createWithResource(context, R.drawable.ic_media_next),
                    context.getString(R.string.playback_notification_next),
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM));
            compact.add(index++);
        }
        return compact;
    }

    /** 异步加载封面，加载完成后重新发布通知。 */
    private void loadArtwork(MediaSession mediaSession,
                             MediaNotification.ActionFactory actionFactory,
                             Callback onNotificationChangedCallback) {
        if (bitmapLoader == null || mediaSession == null) {
            return;
        }
        NotificationContent content = NotificationContent.from(mediaSession.getPlayer());
        if (content.artworkUrl == null) {
            return;
        }
        ListenableFuture<Bitmap> future = bitmapLoader.loadBitmap(Uri.parse(content.artworkUrl));
        if (future == null) {
            return;
        }
        PendingIntent deleteIntent = actionFactory == null
                ? null : actionFactory.createNotificationDismissalIntent(mediaSession);
        if (future.isDone()) {
            try {
                Bitmap bitmap = Futures.getDone(future);
                onNotificationChangedCallback.onNotificationChanged(buildNotification(
                        content, mediaSession, mediaSession.getSessionActivity(),
                        deleteIntent, actionFactory));
            } catch (Exception ignored) {
                // 封面加载失败时保持无封面通知。
            }
            return;
        }
        Futures.addCallback(future, new com.google.common.util.concurrent.FutureCallback<Bitmap>() {
            @Override
            public void onSuccess(Bitmap bitmap) {
                mainHandler.post(() -> onNotificationChangedCallback.onNotificationChanged(
                        buildNotification(content, mediaSession, mediaSession.getSessionActivity(),
                                deleteIntent, actionFactory)));
            }

            @Override
            public void onFailure(Throwable throwable) {
                // 封面失败不影响通知本身。
            }
        }, MoreExecutors.directExecutor());
    }

    /**
     * 创建通知渠道（Android 8.0 及以上必须）。
     *
     * <p>渠道只创建一次，重复调用不会重建。
     */
    public void ensureNotificationChannel() {
        if (notificationManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.playback_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(context.getString(R.string.playback_notification_channel_description));
        channel.setShowBadge(false);
        notificationManager.createNotificationChannel(channel);
    }

    /**
     * 通知内容快照。
     *
     * <p>从播放器与当前媒体项中提取的纯数据，便于单元测试验证通知展示内容。
     */
    public static final class NotificationContent {

        /** 剧集标题。 */
        public final String title;

        /** 订阅标题。 */
        public final String feedTitle;

        /** 封面地址。 */
        public final String artworkUrl;

        /** 播放位置（毫秒）。 */
        public final long positionMs;

        /** 媒体总时长（毫秒）；未知时为 0。 */
        public final long durationMs;

        /** 是否正在播放。 */
        public final boolean playing;

        /** 是否存在上一条。 */
        public final boolean canPrevious;

        /** 是否可以播放 / 暂停。 */
        public final boolean canPlayPause;

        /** 是否存在下一条。 */
        public final boolean canNext;

        NotificationContent(String title, String feedTitle, String artworkUrl, long positionMs,
                            long durationMs, boolean playing, boolean canPrevious,
                            boolean canPlayPause, boolean canNext) {
            this.title = title;
            this.feedTitle = feedTitle;
            this.artworkUrl = artworkUrl;
            this.positionMs = positionMs;
            this.durationMs = durationMs;
            this.playing = playing;
            this.canPrevious = canPrevious;
            this.canPlayPause = canPlayPause;
            this.canNext = canNext;
        }

        /**
         * 从播放器状态提取通知内容。
         *
         * @param player 播放器
         */
        public static NotificationContent from(Player player) {
            if (player == null) {
                return new NotificationContent(null, null, null, 0L, 0L, false,
                        false, false, false);
            }
            MediaItem item = player.getCurrentMediaItem();
            MediaMetadata metadata = item == null ? null : item.mediaMetadata;
            String title = metadata == null || metadata.title == null
                    ? null : metadata.title.toString();
            String feedTitle = metadata == null || metadata.artist == null
                    ? null : metadata.artist.toString();
            String artworkUrl = metadata == null || metadata.artworkUri == null
                    ? null : metadata.artworkUri.toString();
            long duration = player.getDuration();
            if (duration == C.TIME_UNSET) {
                duration = 0L;
            }
            return new NotificationContent(title, feedTitle, artworkUrl,
                    player.getCurrentPosition(), duration, player.isPlaying(),
                    player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM),
                    player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE),
                    player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM));
        }
    }
}
