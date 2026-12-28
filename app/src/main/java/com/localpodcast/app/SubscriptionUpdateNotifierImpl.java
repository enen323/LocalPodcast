package com.localpodcast.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.AppMetaEntity;
import com.localpodcast.core.database.repository.SubscriptionUpdateCollector;
import com.localpodcast.core.model.SubscriptionUpdateSummary;
import com.localpodcast.core.model.repository.SubscriptionNotificationSettingsRepository;
import com.localpodcast.core.model.repository.SubscriptionUpdateNotifier;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * 订阅更新通知的宿主实现：按播客开关汇总未读收件箱，发布一条每日聚合通知。
 *
 * <p>通知权限被拒绝或全局开关关闭时静默跳过，不影响刷新与收件箱（对齐 BG-04）。
 */
@Singleton
public final class SubscriptionUpdateNotifierImpl implements SubscriptionUpdateNotifier {

    /** 订阅更新通知渠道 id。 */
    public static final String CHANNEL_ID = "subscription-updates";

    /** 固定通知 id：多次刷新只更新同一条通知，避免刷屏。 */
    public static final int NOTIFICATION_ID = 2001;

    /** 记录当日是否已提醒的元数据键。 */
    private static final String LAST_NOTIFIED_DAY_KEY = "subscription_update_last_notified_day";

    private final Context context;
    private final AppDatabase database;
    private final SubscriptionUpdateCollector collector;
    private final SubscriptionNotificationSettingsRepository settings;
    private final LocalTimeProvider localTimeProvider;
    private final WriteQueue writeQueue;
    private final NotificationManager notificationManager;

    @Inject
    public SubscriptionUpdateNotifierImpl(@ApplicationContext Context context,
                                          AppDatabase database,
                                          SubscriptionUpdateCollector collector,
                                          SubscriptionNotificationSettingsRepository settings,
                                          LocalTimeProvider localTimeProvider,
                                          WriteQueue writeQueue) {
        this.context = context.getApplicationContext();
        this.database = database;
        this.collector = collector;
        this.settings = settings;
        this.localTimeProvider = localTimeProvider;
        this.writeQueue = writeQueue;
        this.notificationManager =
                (NotificationManager) this.context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    @Override
    public void notifySubscriptionUpdates() {
        if (notificationManager == null) {
            return;
        }
        SubscriptionUpdateSummary summary = collector.collect();
        if (summary.isEmpty()) {
            notificationManager.cancel(NOTIFICATION_ID);
            return;
        }
        if (!settings.isSubscriptionNotificationsEnabled() || !hasNotificationPermission()) {
            return;
        }
        long dayStart = localTimeProvider.startOfDayMillis(localTimeProvider.nowMillis());
        AppMetaEntity last = database.appMetaDao().find(LAST_NOTIFIED_DAY_KEY);
        if (last != null && String.valueOf(dayStart).equals(last.value)) {
            return;
        }
        ensureChannel();
        Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(com.localpodcast.core.playback.R.drawable.ic_media_notification)
                .setContentTitle(summary.title())
                .setContentText(summary.details())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(summary.details()))
                .setContentIntent(contentIntent())
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .build();
        notificationManager.notify(NOTIFICATION_ID, notification);
        AppMetaEntity meta = new AppMetaEntity();
        meta.key = LAST_NOTIFIED_DAY_KEY;
        meta.value = String.valueOf(dayStart);
        try {
            writeQueue.submitAndWait(() -> {
                database.appMetaDao().upsert(meta);
                return null;
            });
        } catch (Exception e) {
            // 记录失败时下次刷新仍可再次提醒，不阻断通知本身
        }
    }

    private boolean hasNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.subscription_updates_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(context.getString(R.string.subscription_updates_channel_description));
        notificationManager.createNotificationChannel(channel);
    }

    private PendingIntent contentIntent() {
        Intent intent = new Intent(context, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_OPEN_INBOX, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
