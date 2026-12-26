package com.localpodcast.core.playback;

import android.content.Context;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import okhttp3.OkHttpClient;

/**
 * ExoPlayer 实例工厂。
 *
 * <p>统一串联 Media3 与 OkHttp 数据源。开启“跳过静音”时使用 Media3 默认音频处理链
 * 中的 {@code SilenceSkippingAudioProcessor}（默认链由 {@code SilenceSkippingAudioProcessor}
 * 与 {@code SonicAudioProcessor} 组成，分别负责跳过静音与变速不变调），
 * 通过播放器的跳过静音开关启用，无需替换音频 sink。
 *
 * <p>倍速参数由 {@code SonicAudioProcessor} 或音频轨参数实现，
 * 音调始终保持 1.0（不变调）。
 */
public final class ExoPlayerFactory {

    private ExoPlayerFactory() {
    }

    /**
     * 创建播放器（不启用跳过静音）。
     */
    @OptIn(markerClass = UnstableApi.class)
    public static ExoPlayer create(Context context, OkHttpClient okHttpClient) {
        return create(context, okHttpClient, false);
    }

    /**
     * 创建数据源工厂：本地文件走文件数据源，网络流走 OkHttp。
     *
     * <p>已下载剧集播放时因此不会产生任何 HTTP 请求（离线播放）。
     *
     * @param context      应用上下文
     * @param okHttpClient 网络客户端
     */
    public static DefaultDataSource.Factory createDataSourceFactory(Context context,
                                                                    OkHttpClient okHttpClient) {
        return new DefaultDataSource.Factory(context, new OkHttpDataSource.Factory(okHttpClient));
    }

    /**
     * 创建播放器。
     *
     * @param skipSilence 是否启用跳过静音
     */
    @OptIn(markerClass = UnstableApi.class)
    public static ExoPlayer create(Context context, OkHttpClient okHttpClient, boolean skipSilence) {
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(context);
        // 允许音频轨直接应用播放参数；变速由系统或 Sonic 处理，音调保持不变。
        renderersFactory.setEnableAudioTrackPlaybackParams(true);
        ExoPlayer player = new ExoPlayer.Builder(context, renderersFactory)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(
                        createDataSourceFactory(context, okHttpClient)))
                .build();
        // 默认音频处理链内置 SilenceSkippingAudioProcessor，开关即可生效。
        player.setSkipSilenceEnabled(skipSilence);
        return player;
    }
}
