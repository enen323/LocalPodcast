package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaSession;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.PlaybackMediaItem;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.Arrays;
import java.util.List;

import okhttp3.OkHttpClient;

/**
 * 媒体会话与播放器状态同步的单测（验收项 BG-03 / BG-08）。
 *
 * <p>用真实的 ExoPlayer 与 MediaSession 验证：会话的队列、元数据、倍速与可用命令
 * 与播放器一致；有相邻剧集时上一条/下一条命令可用（锁屏与耳机媒体键据此切歌）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackSessionSyncTest {

    private Context context;
    private ExoPlayerGateway gateway;
    private MediaSession session;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        gateway = new ExoPlayerGateway(context, new OkHttpClient());
    }

    @After
    public void tearDown() {
        if (session != null) {
            session.release();
            session = null;
        }
        if (gateway != null) {
            gateway.release();
            gateway = null;
        }
    }

    @Test
    public void theSessionPublishesTheQueueAndMetadataOfThePlayer() {
        List<PlaybackMediaItem> items = Arrays.asList(
                new PlaybackMediaItem(1L, "第一集", "示例订阅", "https://example.com/1.png",
                        "https://example.com/1.mp3", "audio/mpeg"),
                new PlaybackMediaItem(2L, "第二集", "示例订阅", "https://example.com/2.png",
                        "https://example.com/2.mp3", "audio/mpeg"));

        gateway.preparePlaylist(items, 0, 0L);
        session = new MediaSession.Builder(context, gateway.getPlayer()).build();
        ShadowLooper.idleMainLooper();

        Player player = session.getPlayer();
        assertEquals("会话应当包含完整队列", 2, player.getMediaItemCount());
        assertEquals("第一集", player.getMediaItemAt(0).mediaMetadata.title);
        assertEquals("示例订阅", player.getMediaItemAt(0).mediaMetadata.artist);
        assertEquals("https://example.com/1.png",
                player.getMediaItemAt(0).mediaMetadata.artworkUri.toString());
    }

    @Test
    public void theSessionReportsThePlaybackSpeedOfThePlayer() {
        List<PlaybackMediaItem> items = Arrays.asList(
                new PlaybackMediaItem(1L, "第一集", "示例订阅", null,
                        "https://example.com/1.mp3", "audio/mpeg"));

        gateway.preparePlaylist(items, 0, 0L);
        gateway.setSpeed(1.5f);
        session = new MediaSession.Builder(context, gateway.getPlayer()).build();
        ShadowLooper.idleMainLooper();

        assertEquals(1.5f, session.getPlayer().getPlaybackParameters().speed, 0.0001f);
    }

    @Test
    public void theSessionExposesTheCurrentPlaybackState() {
        List<PlaybackMediaItem> items = Arrays.asList(
                new PlaybackMediaItem(1L, "第一集", "示例订阅", null,
                        "https://example.com/1.mp3", "audio/mpeg"));

        gateway.preparePlaylist(items, 0, 0L);
        session = new MediaSession.Builder(context, gateway.getPlayer()).build();
        ShadowLooper.idleMainLooper();

        Player player = session.getPlayer();
        assertEquals("会话应当与播放器报告同一状态",
                gateway.getPlayer().getPlaybackState(), player.getPlaybackState());
        assertTrue("会话应当可以播放暂停",
                player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE));
    }

    @Test
    public void mediaKeysCanSwitchTracksWhenTheQueueHasNeighbours() {
        List<PlaybackMediaItem> items = Arrays.asList(
                new PlaybackMediaItem(1L, "第一集", "示例订阅", null,
                        "https://example.com/1.mp3", "audio/mpeg"),
                new PlaybackMediaItem(2L, "第二集", "示例订阅", null,
                        "https://example.com/2.mp3", "audio/mpeg"));

        gateway.preparePlaylist(items, 0, 0L);
        session = new MediaSession.Builder(context, gateway.getPlayer()).build();
        ShadowLooper.idleMainLooper();

        Player player = session.getPlayer();
        assertTrue("存在下一条时必须支持下一首命令",
                player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM));
        assertTrue("第一条之前没有上一条时不应提供上一首命令",
                !player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM));
        assertTrue("必须支持播放暂停命令",
                player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE));

        // 跳到最后一条后可以回到上一条。
        player.seekTo(1, 0L);
        ShadowLooper.idleMainLooper();
        assertTrue("存在上一条时必须支持上一首命令",
                player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM));
    }

    @Test
    public void mediaKeysCannotSwitchTracksWithASingleItem() {
        List<PlaybackMediaItem> items = Arrays.asList(
                new PlaybackMediaItem(1L, "第一集", "示例订阅", null,
                        "https://example.com/1.mp3", "audio/mpeg"));

        gateway.preparePlaylist(items, 0, 0L);
        session = new MediaSession.Builder(context, gateway.getPlayer()).build();
        ShadowLooper.idleMainLooper();

        Player player = session.getPlayer();
        assertTrue("只有一集时不应提供下一首命令",
                !player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM));
        assertTrue("只有一集时不应提供上一首命令",
                !player.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM));
    }

    @Test
    public void theQueueItemsCarryTheMediaIdUsedByTheSession() {
        List<PlaybackMediaItem> items = Arrays.asList(
                new PlaybackMediaItem(7L, "第七集", "示例订阅", null,
                        "https://example.com/7.mp3", "audio/mpeg"));

        gateway.preparePlaylist(items, 0, 0L);
        session = new MediaSession.Builder(context, gateway.getPlayer()).build();
        ShadowLooper.idleMainLooper();

        MediaItem current = session.getPlayer().getCurrentMediaItem();
        assertEquals("7", current.mediaId);
        assertEquals(7L, gateway.getCurrentEpisodeId());
    }
}
