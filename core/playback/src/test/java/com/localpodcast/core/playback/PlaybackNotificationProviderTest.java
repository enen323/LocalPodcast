package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.test.core.app.ApplicationProvider;

import com.google.common.collect.ImmutableList;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 媒体通知提供器单测（验收项 BG-02）。
 *
 * <p>覆盖通知内容的提取（标题、订阅、封面、进度、可用操作），
 * 以及通知渠道的创建。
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

        assertEquals(null, content.title);
        assertEquals(null, content.feedTitle);
        assertEquals(0L, content.positionMs);
        assertFalse(content.playing);
    }

    @Test
    public void notificationChannelIsCreatedForThePlayback() {
        Context context = ApplicationProvider.getApplicationContext();
        PlaybackNotificationProvider provider = new PlaybackNotificationProvider(context, null);

        provider.createNotification(null, ImmutableList.of(), null, null);

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull(manager);
        NotificationChannel channel =
                manager.getNotificationChannel(PlaybackNotificationProvider.CHANNEL_ID);
        assertNotNull(channel);
        assertEquals(PlaybackNotificationProvider.CHANNEL_ID, channel.getId());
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
}
