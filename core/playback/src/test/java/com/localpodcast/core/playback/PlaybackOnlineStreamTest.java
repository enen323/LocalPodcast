package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.MediaSourceType;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 在线流播放单测：未下载的剧集直接以网络流播放，本地文件优先，
 * 本地文件缺失时回退到在线流，重定向与 HLS 地址均可正常处理。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackOnlineStreamTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private PlaybackFakes.FakePlayerGateway gateway;
    private EpisodeRepository episodeRepository;
    private FeedRepository feedRepository;
    private PlaybackController controller;

    @Before
    public void setUp() {
        gateway = new PlaybackFakes.FakePlayerGateway();
        episodeRepository = mock(EpisodeRepository.class);
        feedRepository = mock(FeedRepository.class);
        when(feedRepository.findPlaybackPreferences(1L)).thenReturn(PlaybackPreferences.followGlobal());
        when(episodeRepository.checkLocalMedia(anyLong())).thenReturn(LocalMediaCheck.none());
        controller = new PlaybackController(new PlaybackFakes.FakeQueueRepository(),
                new PlaybackFakes.FakeProgressRepository(), new PlaybackFakes.FakeSettingsRepository(),
                episodeRepository, feedRepository, new PlaybackFakes.FakeClock(1_000L),
                Runnable::run, Runnable::run, new PlaybackFakes.FakeScheduler(), url -> null);
        controller.attachPlayer(gateway);
    }

    @Test
    public void undownloadedEpisodeIsPlayedFromTheOnlineStream() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");

        controller.playNow(1L);

        assertEquals("https://example.com/a.mp3", gateway.preparedUri());
        assertEquals("audio/mpeg", gateway.preparedMimeType());
        assertTrue("未下载的剧集应直接播放在线流", gateway.isPlaying());
        assertEquals(MediaSourceType.STREAM, controller.getCurrentSourceType());
    }

    @Test
    public void missingLocalFileFallsBackToTheOnlineStream() {
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        // 下载记录显示已完成，但本地文件已经缺失。
        when(episodeRepository.checkLocalMedia(1L))
                .thenReturn(LocalMediaCheck.missing("本地文件缺失，请重新下载"));

        controller.playNow(1L);

        assertEquals("https://example.com/a.mp3", gateway.preparedUri());
        assertTrue(gateway.isPlaying());
    }

    @Test
    public void localFileIsPreferredOverTheOnlineStream() throws Exception {
        java.io.File local = java.io.File.createTempFile("local", ".mp3");
        local.deleteOnExit();
        String path = local.getAbsolutePath();
        registerEpisode(1L, "https://example.com/a.mp3", "audio/mpeg");
        when(episodeRepository.checkLocalMedia(1L))
                .thenReturn(LocalMediaCheck.available(path));
        when(episodeRepository.findLocalFilePath(1L)).thenReturn(path);

        controller.playNow(1L);

        assertEquals(path, gateway.preparedUri());
        assertEquals("本地文件的 MIME 由文件名推导", "audio/mpeg", gateway.preparedMimeType());
        assertEquals(MediaSourceType.LOCAL_FILE, controller.getCurrentSourceType());
    }

    @Test
    public void hlsAddressIsPlayedWithTheHlsMimeType() {
        registerEpisode(1L, "https://example.com/live.m3u8", "application/x-mpegURL");

        controller.playNow(1L);

        assertEquals("https://example.com/live.m3u8", gateway.preparedUri());
        assertEquals("application/x-mpegURL", gateway.preparedMimeType());
        assertEquals(MediaSourceType.HLS_STREAM, controller.getCurrentSourceType());
    }

    @Test
    public void localMimeTypeIsDerivedFromTheDownloadedFileName() {
        assertEquals("audio/mpeg", MediaSourceResolver.resolveMimeType(
                new Episode(), MediaSourceType.LOCAL_FILE, "/data/local/12.mp3"));
        assertEquals("audio/mp4", MediaSourceResolver.resolveMimeType(
                new Episode(), MediaSourceType.LOCAL_FILE, "/data/local/12.m4a"));
        assertNull("扩展名未知时交由播放器自行识别", MediaSourceResolver.resolveMimeType(
                new Episode(), MediaSourceType.LOCAL_FILE, "/data/local/12.bin"));
    }

    @Test
    public void onlineStreamFollowsRedirects() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setResponseCode(302)
                .setHeader("Location", "/real.mp3"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("audio-bytes"));
        server.start();
        try {
            AtomicInteger requests = new AtomicInteger();
            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(chain -> {
                        requests.incrementAndGet();
                        return chain.proceed(chain.request());
                    })
                    .build();
            Context context = ApplicationProvider.getApplicationContext();
            ExoPlayer player = ExoPlayerFactory.create(context, client);
            try {
                player.setMediaItem(new MediaItem.Builder()
                        .setUri(server.url("/redirect.mp3").toString())
                        .build());
                player.prepare();
                ShadowLooper.idleMainLooper();
                ShadowLooper.idleMainLooper();

                okhttp3.mockwebserver.RecordedRequest redirect =
                        server.takeRequest(2_000L, java.util.concurrent.TimeUnit.MILLISECONDS);
                okhttp3.mockwebserver.RecordedRequest actual =
                        server.takeRequest(2_000L, java.util.concurrent.TimeUnit.MILLISECONDS);
                assertEquals("/redirect.mp3", redirect.getPath());
                assertEquals("重定向后应请求真实地址", "/real.mp3", actual.getPath());
                assertTrue("重定向后播放器应进入准备状态，实际 " + player.getPlaybackState(),
                        player.getPlaybackState() != Player.STATE_IDLE);
            } finally {
                player.release();
            }
        } finally {
            server.shutdown();
        }
    }

    private void registerEpisode(long episodeId, String url, String mimeType) {
        Episode episode = new Episode();
        episode.id = episodeId;
        episode.feedId = 1L;
        episode.title = "第 " + episodeId + " 期";
        episode.enclosureUrl = url;
        episode.mimeType = mimeType;
        episode.mediaKind = MediaKind.AUDIO;
        when(episodeRepository.findEpisodeById(episodeId)).thenReturn(episode);
        when(episodeRepository.findLocalFilePath(episodeId)).thenReturn(null);
        Feed feed = new Feed();
        feed.id = 1L;
        feed.title = "示例订阅";
        when(feedRepository.findFeedById(1L)).thenReturn(feed);
    }
}
