package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.core.app.NotificationCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.CommandButton;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.Shadows;

import java.util.ArrayList;
import java.util.List;

/**
 * 媒体通知提供器单测（验收项 BG-01 / BG-02）。
 *
 * <p>覆盖：通知内容（标题、订阅、进度）、上一条/播放暂停/下一条操作命令、
 * 点击通知回到播放器页的 Intent、通知渠道配置。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackNotificationProviderTest {

    @Test
    public void contentIsTakenFromTheCurrentMediaItem() {
        Player player = mock(Player.class);
        when(player.getCurrentMediaItem()).thenReturn(mediaItem());
        when(player.getCurrentPosition()).thenReturn(3_000L);
        when(player.getDuration()).thenReturn(60_000L);
        when(player.isPlaying()).thenReturn(true);
        when(player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)).thenReturn(true);
        when(player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)).thenReturn(true);
        when(player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)).thenReturn(true);

        PlaybackNotificationProvider.NotificationContent content =
                PlaybackNotificationProvider.NotificationContent.from(player);

        assertEquals("剧集标题", content.title);
        assertEquals("订阅名", content.feedTitle);
        assertEquals("https://example.com/cover.png", content.artworkUrl);
        assertEquals(3_000L, content.positionMs);
        assertEquals(60_000L, content.durationMs);
        assertTrue(content.playing);
        assertTrue(content.canPrevious);
        assertTrue(content.canPlayPause);
        assertTrue(content.canNext);
    }

    @Test
    public void adjacentItemsControlThePreviousAndNextActions() {
        Player player = mock(Player.class);
        when(player.getCurrentMediaItem()).thenReturn(mediaItem());
        when(player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)).thenReturn(true);

        PlaybackNotificationProvider.NotificationContent content =
                PlaybackNotificationProvider.NotificationContent.from(player);

        assertFalse(content.canPrevious);
        assertFalse(content.canNext);
        assertTrue(content.canPlayPause);
    }

    @Test
    public void unknownDurationIsReportedAsZero() {
        Player player = mock(Player.class);
        when(player.getCurrentMediaItem()).thenReturn(mediaItem());
        when(player.getDuration()).thenReturn(androidx.media3.common.C.TIME_UNSET);

        PlaybackNotificationProvider.NotificationContent content =
                PlaybackNotificationProvider.NotificationContent.from(player);

        assertEquals(0L, content.durationMs);
    }

    @Test
    public void emptyPlayerProducesEmptyContent() {
        Player player = mock(Player.class);

        PlaybackNotificationProvider.NotificationContent content =
                PlaybackNotificationProvider.NotificationContent.from(player);

        assertNull(content.title);
        assertNull(content.feedTitle);
        assertEquals(0L, content.positionMs);
        assertFalse(content.playing);
    }

    @Test
    public void notificationShowsTitleFeedAndProgress() {
        Context context = ApplicationProvider.getApplicationContext();
        PlaybackNotificationProvider provider = new PlaybackNotificationProvider(context, null);
        PlaybackNotificationProvider.NotificationContent content =
                new PlaybackNotificationProvider.NotificationContent(
                        "剧集标题", "订阅名", null, 3_000L, 60_000L, true, false, true, true);

        MediaNotification notification = provider.buildNotification(content, null, null, null, null);

        Notification built = notification.notification;
        assertEquals("剧集标题", built.extras.getString(Notification.EXTRA_TITLE));
        assertEquals("订阅名", built.extras.getString(Notification.EXTRA_TEXT));
        assertEquals("通知应当带上播放进度", 3_000, Shadows.shadowOf(built).getProgress());
    }

    @Test
    public void notificationOffersPreviousPlayPauseAndNextCommands() {
        Context context = ApplicationProvider.getApplicationContext();
        PlaybackNotificationProvider provider = new PlaybackNotificationProvider(context, null);
        FakeActionFactory actionFactory = new FakeActionFactory();
        PlaybackNotificationProvider.NotificationContent content =
                new PlaybackNotificationProvider.NotificationContent(
                        "剧集标题", "订阅名", null, 0L, 60_000L, false, true, true, true);

        MediaNotification notification =
                provider.buildNotification(content, null, null, null, actionFactory);

        assertEquals(3, actionFactory.commands.size());
        assertEquals(Integer.valueOf(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM),
                actionFactory.commands.get(0));
        assertEquals(Integer.valueOf(Player.COMMAND_PLAY_PAUSE), actionFactory.commands.get(1));
        assertEquals(Integer.valueOf(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM),
                actionFactory.commands.get(2));
        assertEquals(3, notification.notification.actions.length);
    }

    @Test
    public void notificationOnlyOffersPlayPauseWithoutNeighbours() {
        Context context = ApplicationProvider.getApplicationContext();
        PlaybackNotificationProvider provider = new PlaybackNotificationProvider(context, null);
        FakeActionFactory actionFactory = new FakeActionFactory();
        PlaybackNotificationProvider.NotificationContent content =
                new PlaybackNotificationProvider.NotificationContent(
                        "剧集标题", "订阅名", null, 0L, 60_000L, false, false, true, false);

        provider.buildNotification(content, null, null, null, actionFactory);

        assertEquals(1, actionFactory.commands.size());
        assertEquals(Integer.valueOf(Player.COMMAND_PLAY_PAUSE), actionFactory.commands.get(0));
    }

    @Test
    public void tappingTheNotificationReturnsToThePlayerPage() {
        Context context = ApplicationProvider.getApplicationContext();
        PlaybackNotificationProvider provider = new PlaybackNotificationProvider(context, null);
        PlaybackNotificationProvider.NotificationContent content =
                new PlaybackNotificationProvider.NotificationContent(
                        "剧集标题", "订阅名", null, 0L, 60_000L, false, false, true, false);
        Intent intent = PlaybackService.buildSessionActivityIntent(context);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        MediaNotification notification =
                provider.buildNotification(content, null, pendingIntent, null, null);

        assertNotNull(notification.notification.contentIntent);
        Intent saved = Shadows.shadowOf(notification.notification.contentIntent).getSavedIntent();
        assertNotNull(saved);
        assertTrue(saved.getBooleanExtra(PlaybackService.EXTRA_OPEN_PLAYER, false));
    }

    @Test
    public void notificationChannelIsCreatedForThePlayback() {
        Context context = ApplicationProvider.getApplicationContext();
        PlaybackNotificationProvider provider = new PlaybackNotificationProvider(context, null);

        provider.ensureNotificationChannel();

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull(manager);
        NotificationChannel channel =
                manager.getNotificationChannel(PlaybackNotificationProvider.CHANNEL_ID);
        assertNotNull(channel);
        assertEquals(PlaybackNotificationProvider.CHANNEL_ID, channel.getId());
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.getImportance());
        assertFalse(channel.canShowBadge());
    }

    @Test
    public void theChannelIdIsStable() {
        assertEquals("localpodcast_playback", PlaybackNotificationProvider.CHANNEL_ID);
    }

    private static MediaItem mediaItem() {
        MediaMetadata metadata = new MediaMetadata.Builder()
                .setTitle("剧集标题")
                .setArtist("订阅名")
                .setArtworkUri(Uri.parse("https://example.com/cover.png"))
                .build();
        return new MediaItem.Builder()
                .setMediaId("1")
                .setUri("https://example.com/a.mp3")
                .setMediaMetadata(metadata)
                .build();
    }

    /** 测试替身：记录通知上的操作命令。 */
    private static final class FakeActionFactory implements MediaNotification.ActionFactory {

        final List<Integer> commands = new ArrayList<>();

        @Override
        public NotificationCompat.Action createMediaAction(MediaSession mediaSession, IconCompat icon,
                                                           CharSequence title, @Player.Command int command) {
            commands.add(command);
            return new NotificationCompat.Action(icon, title, null);
        }

        @Override
        public NotificationCompat.Action createCustomAction(MediaSession mediaSession, IconCompat icon,
                                                            CharSequence title, String customAction,
                                                            Bundle extras) {
            return null;
        }

        @Override
        public NotificationCompat.Action createCustomActionFromCustomCommandButton(
                MediaSession mediaSession, CommandButton customCommandButton) {
            return null;
        }

        @Override
        public PendingIntent createMediaActionPendingIntent(MediaSession mediaSession,
                                                            @Player.Command int command) {
            return null;
        }
    }
}
