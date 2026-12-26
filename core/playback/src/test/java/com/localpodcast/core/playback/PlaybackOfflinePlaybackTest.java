package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.FileDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 离线播放的单测（验收项 PLAY-09）。
 *
 * <p>覆盖：本地文件由文件数据源读取（不经过网络）；播放网络流确实会发出 HTTP 请求，
 * 说明请求计数有效；播放本地文件全程没有任何 HTTP 请求。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackOfflinePlaybackTest {

    private Context context;
    private AtomicInteger httpRequests;
    private OkHttpClient client;
    private ExoPlayer player;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        httpRequests = new AtomicInteger();
        client = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    httpRequests.incrementAndGet();
                    return chain.proceed(chain.request());
                })
                .build();
    }

    @After
    public void tearDown() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    @Test
    public void localFilesAreReadFromTheFileSystemWithoutHttp() throws Exception {
        File file = writeWavFile();
        DataSource dataSource =
                ExoPlayerFactory.createDataSourceFactory(context, client).createDataSource();

        dataSource.open(new DataSpec(Uri.parse(file.getAbsolutePath())));
        byte[] buffer = new byte[32];
        int read = dataSource.read(buffer, 0, buffer.length);

        assertTrue("本地文件应当能被直接读取", read > 0);
        assertEquals("读取本地文件不应产生 HTTP 请求", 0, httpRequests.get());
        dataSource.close();
    }

    @Test
    public void playingAnOnlineStreamIssuesHttpRequests() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setBody("audio-bytes"));
        server.start();
        try {
            player = ExoPlayerFactory.create(context, client);
            player.setMediaItem(new MediaItem.Builder()
                    .setUri(server.url("/episode.mp3").toString())
                    .build());
            player.prepare();

            assertTrue("网络流播放应当发出 HTTP 请求", awaitRequest(3_000L));
        } finally {
            server.shutdown();
        }
    }

    @Test
    public void playingALocalFileIssuesNoHttpRequests() throws Exception {
        File file = writeWavFile();
        player = ExoPlayerFactory.create(context, client);
        player.setMediaItem(new MediaItem.Builder().setUri(file.getAbsolutePath()).build());
        player.prepare();

        // 让播放器的准备流程在主线程上真正跑完。
        ShadowLooper.idleMainLooper();
        ShadowLooper.idleMainLooper();

        assertEquals("播放本地文件不应产生任何 HTTP 请求", 0, httpRequests.get());
    }

    @Test
    public void theLocalFileIsActuallyRead() throws Exception {
        File file = writeWavFile();
        player = ExoPlayerFactory.create(context, client);
        player.setMediaItem(new MediaItem.Builder().setUri(file.getAbsolutePath()).build());
        player.prepare();

        ShadowLooper.idleMainLooper();
        ShadowLooper.idleMainLooper();

        assertTrue("本地文件应当被播放器读取，实际状态 " + player.getPlaybackState(),
                player.getPlaybackState() != Player.STATE_IDLE);
        assertEquals("读取本地文件不应产生 HTTP 请求", 0, httpRequests.get());
    }

    /** 等待请求计数大于 0。 */
    private boolean awaitRequest(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (httpRequests.get() > 0) {
                return true;
            }
            Thread.sleep(20L);
        }
        return httpRequests.get() > 0;
    }

    /** 写出一个最小的 WAV 文件（PCM 静音），供播放器直接解码。 */
    private File writeWavFile() throws IOException {
        File file = new File(context.getCacheDir(), "offline-episode.wav");
        int sampleRate = 8_000;
        int samples = 8_000;
        int dataSize = samples * 2;
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write("RIFF".getBytes("US-ASCII"));
            writeIntLE(output, 36 + dataSize);
            output.write("WAVEfmt ".getBytes("US-ASCII"));
            writeIntLE(output, 16);
            writeShortLE(output, 1);
            writeShortLE(output, 1);
            writeIntLE(output, sampleRate);
            writeIntLE(output, sampleRate * 2);
            writeShortLE(output, 2);
            writeShortLE(output, 16);
            output.write("data".getBytes("US-ASCII"));
            writeIntLE(output, dataSize);
            for (int i = 0; i < samples; i++) {
                writeShortLE(output, 0);
            }
        }
        return file;
    }

    private void writeIntLE(FileOutputStream output, int value) throws IOException {
        output.write(value & 0xFF);
        output.write((value >> 8) & 0xFF);
        output.write((value >> 16) & 0xFF);
        output.write((value >> 24) & 0xFF);
    }

    private void writeShortLE(FileOutputStream output, int value) throws IOException {
        output.write(value & 0xFF);
        output.write((value >> 8) & 0xFF);
    }
}
