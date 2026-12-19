package com.localpodcast.core.playback;

import android.content.Context;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import okhttp3.OkHttpClient;

/**
 * ExoPlayer 实例工厂。
 *
 * <p>M0 骨架：仅串联 Media3 与 OkHttp 数据源，验证依赖组合可用；
 * 队列、进度持久化、MediaSession 服务在 M3 / M4 补齐。
 */
public final class ExoPlayerFactory {

    private ExoPlayerFactory() {
    }

    @OptIn(markerClass = UnstableApi.class)
    public static ExoPlayer create(Context context, OkHttpClient okHttpClient) {
        OkHttpDataSource.Factory dataSourceFactory = new OkHttpDataSource.Factory(okHttpClient);
        return new ExoPlayer.Builder(context)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(dataSourceFactory))
                .build();
    }
}
