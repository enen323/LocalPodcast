package com.localpodcast.core.playback;

import android.content.Context;
import android.media.audiofx.LoudnessEnhancer;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.localpodcast.core.model.PlaybackMediaItem;

import okhttp3.OkHttpClient;

/**
 * 基于 ExoPlayer 的播放器实现。
 *
 * <p>封装 Media3 调用并把播放器事件翻译为 {@link PlayerGateway.Listener} 回调；
 * 音量增强通过系统 {@link LoudnessEnhancer} 作用于音频会话，跳过静音通过
 * 带 {@code SilenceSkippingAudioProcessor} 的音频 sink 配置实现。
 */
public final class ExoPlayerGateway implements PlayerGateway {

    private final Context context;
    private final OkHttpClient okHttpClient;

    private ExoPlayer player;
    private boolean skipSilence;
    private Listener listener;
    private LoudnessEnhancer loudnessEnhancer;
    private int volumeBoostDb;

    public ExoPlayerGateway(Context context, OkHttpClient okHttpClient) {
        this.context = context.getApplicationContext();
        this.okHttpClient = okHttpClient;
        this.player = createPlayer(false);
    }

    /** 底层播放器实例，供媒体会话使用。 */
    public Player getPlayer() {
        return player;
    }

    @OptIn(markerClass = UnstableApi.class)
    private ExoPlayer createPlayer(boolean withSilenceSkipping) {
        ExoPlayer created = ExoPlayerFactory.create(context, okHttpClient, withSilenceSkipping);
        created.addListener(playerListener);
        return created;
    }

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int playbackState) {
            if (listener != null) {
                listener.onStateChanged(playbackState);
                if (playbackState == Player.STATE_ENDED) {
                    // 播放列表播完：当前项结束，交由播放核心处理。
                    listener.onMediaEnded();
                }
            }
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            if (listener != null) {
                listener.onIsPlayingChanged(isPlaying);
            }
        }

        @Override
        public void onPositionDiscontinuity(Player.PositionInfo oldPositionInfo,
                                             Player.PositionInfo newPositionInfo, int reason) {
            if (listener != null) {
                listener.onPositionDiscontinuity(newPositionInfo.positionMs);
            }
        }

        @Override
        public void onMediaItemTransition(MediaItem mediaItem, int reason) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && listener != null) {
                // 播放列表内自动推进：当前项已结束，播放核心据此切换当前剧集。
                listener.onMediaItemAdvanced(episodeIdOf(mediaItem));
            }
        }

        @Override
        public void onPlayerError(PlaybackException error) {
            if (listener != null) {
                listener.onError(PlaybackErrorMapper.map(error));
            }
        }

        @Override
        public void onAudioSessionIdChanged(int audioSessionId) {
            applyVolumeBoost();
        }
    };

    @Override
    public void prepare(long episodeId, String uri, String mimeType, long startPositionMs) {
        MediaItem item = MediaItemFactory.create(episodeId, uri, mimeType);
        player.setMediaItems(Collections.singletonList(item), 0, Math.max(0L, startPositionMs));
        player.prepare();
    }

    @Override
    public void play() {
        player.play();
    }

    @Override
    public void pause() {
        player.pause();
    }

    @Override
    public void stop() {
        player.stop();
    }

    @Override
    public void seekTo(long positionMs) {
        player.seekTo(Math.max(0L, positionMs));
    }

    @Override
    public long getPositionMs() {
        return player.getCurrentPosition();
    }

    @Override
    public long getDurationMs() {
        long duration = player.getDuration();
        return duration == androidx.media3.common.C.TIME_UNSET ? 0L : duration;
    }

    @Override
    public long getBufferedPositionMs() {
        return player.getBufferedPosition();
    }

    @Override
    public boolean isPlaying() {
        return player.isPlaying();
    }

    @Override
    public int getState() {
        return player.getPlaybackState();
    }

    @Override
    public void setSpeed(float speed) {
        player.setPlaybackParameters(new PlaybackParameters(speed, 1.0f));
    }

    @Override
    public void setVolumeBoostDb(int gainDb) {
        this.volumeBoostDb = gainDb;
        applyVolumeBoost();
    }

    @Override
    public void setSkipSilence(boolean enabled) {
        if (skipSilence == enabled) {
            return;
        }
        skipSilence = enabled;
        // 默认音频处理链内置 SilenceSkippingAudioProcessor，开关即可生效且不中断播放。
        player.setSkipSilenceEnabled(enabled);
    }

    @Override
    public void setListener(Listener newListener) {
        this.listener = newListener;
    }

    @Override
    public void preparePlaylist(List<PlaybackMediaItem> items, int startIndex, long startPositionMs) {
        if (items == null || items.isEmpty()) {
            return;
        }
        int index = Math.max(0, Math.min(startIndex, items.size() - 1));
        List<MediaItem> mediaItems = new ArrayList<>(items.size());
        for (PlaybackMediaItem item : items) {
            mediaItems.add(MediaItemFactory.create(item));
        }
        player.setMediaItems(mediaItems, index, Math.max(0L, startPositionMs));
        player.prepare();
    }

    @Override
    public void updatePlaylist(List<PlaybackMediaItem> items, int currentIndex) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<MediaItem> mediaItems = new ArrayList<>(items.size());
        for (PlaybackMediaItem item : items) {
            mediaItems.add(MediaItemFactory.create(item));
        }
        int count = player.getMediaItemCount();
        if (count == 0) {
            player.setMediaItems(mediaItems);
            return;
        }
        // 整体替换播放列表：当前项内容不变时播放器可以无缝继续播放。
        player.replaceMediaItems(0, count, mediaItems);
    }

    @Override
    public void setVolume(float volume) {
        player.setVolume(Math.max(0f, Math.min(1f, volume)));
    }

    @Override
    public long getCurrentEpisodeId() {
        return episodeIdOf(player.getCurrentMediaItem());
    }

    /** 从媒体项解析剧集 id。 */
    private static long episodeIdOf(MediaItem mediaItem) {
        if (mediaItem == null || mediaItem.mediaId == null) {
            return -1L;
        }
        try {
            return Long.parseLong(mediaItem.mediaId);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /** 释放播放器与音效资源。 */
    public void release() {
        releaseVolumeBoost();
        player.removeListener(playerListener);
        player.release();
    }

    /** 应用音量增强增益（dB → 毫贝尔）。 */
    private void applyVolumeBoost() {
        if (volumeBoostDb <= 0) {
            releaseVolumeBoost();
            return;
        }
        int audioSessionId = player.getAudioSessionId();
        if (audioSessionId <= 0) {
            return;
        }
        try {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = new LoudnessEnhancer(audioSessionId);
            }
            loudnessEnhancer.setTargetGain(volumeBoostDb * 1000);
            loudnessEnhancer.setEnabled(true);
        } catch (RuntimeException e) {
            loudnessEnhancer = null;
        }
    }

    private void releaseVolumeBoost() {
        if (loudnessEnhancer != null) {
            try {
                loudnessEnhancer.release();
            } catch (RuntimeException ignored) {
                // 释放失败不影响播放
            }
            loudnessEnhancer = null;
        }
    }
}
