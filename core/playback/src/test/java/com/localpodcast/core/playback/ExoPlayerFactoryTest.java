package com.localpodcast.core.playback;

import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.media3.exoplayer.ExoPlayer;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import okhttp3.OkHttpClient;

/**
 * 验证 Media3 与 OkHttp 数据源的组合可以正常装配出 ExoPlayer 实例。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ExoPlayerFactoryTest {

    @Test
    public void playerIsCreatedWithOkHttpDataSource() {
        Context context = ApplicationProvider.getApplicationContext();

        ExoPlayer player = ExoPlayerFactory.create(context, new OkHttpClient());

        assertNotNull(player);
        player.release();
    }
}
