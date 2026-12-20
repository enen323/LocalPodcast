package com.localpodcast.core.playback;

import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.model.PlaybackMediaItem;

import java.util.List;

/**
 * 播放器抽象：把播放控制从 Media3 的具体类型中解耦，便于用测试替身驱动核心逻辑。
 */
public interface PlayerGateway {

    /** 播放器空闲状态，取值与 Media3 的 {@code Player.STATE_*} 一致。 */
    int STATE_IDLE = 1;

    /** 缓冲中。 */
    int STATE_BUFFERING = 2;

    /** 可播放。 */
    int STATE_READY = 3;

    /** 播放结束。 */
    int STATE_ENDED = 4;

    /**
     * 装载媒体并准备播放。
     *
     * @param episodeId      剧集 id
     * @param uri            播放地址
     * @param mimeType       MIME 类型，可为 null
     * @param startPositionMs 起始位置（毫秒）
     */
    void prepare(long episodeId, String uri, String mimeType, long startPositionMs);

    /** 播放。 */
    void play();

    /** 暂停。 */
    void pause();

    /** 停止并释放当前媒体。 */
    void stop();

    /** 跳转到指定位置。 */
    void seekTo(long positionMs);

    /** 当前播放位置（毫秒）。 */
    long getPositionMs();

    /** 媒体总时长（毫秒）；未知时为 0。 */
    long getDurationMs();

    /** 已缓冲到的位置（毫秒）。 */
    long getBufferedPositionMs();

    /** 是否正在播放。 */
    boolean isPlaying();

    /** 播放状态，取值与 Media3 的 {@code Player.STATE_*} 一致。 */
    int getState();

    /** 设置倍速。 */
    void setSpeed(float speed);

    /** 设置音量增强增益（dB），0 表示关闭。 */
    void setVolumeBoostDb(int gainDb);

    /** 设置是否跳过静音。 */
    void setSkipSilence(boolean enabled);

    /** 设置监听器；传 null 表示解除监听。 */
    void setListener(Listener listener);

    /**
     * 装载播放列表：把队列中的全部剧集交给播放器。
     *
     * <p>播放列表让媒体会话拥有完整的时间线，上一条 / 下一条与系统媒体控件才能
     * 正确导航。默认实现退化为只装载当前项，测试替身无需感知播放列表。
     *
     * @param items           播放列表
     * @param startIndex      当前播放项下标
     * @param startPositionMs 起始位置（毫秒）
     */
    default void preparePlaylist(List<PlaybackMediaItem> items, int startIndex, long startPositionMs) {
        if (items == null || items.isEmpty()) {
            return;
        }
        int index = Math.max(0, Math.min(startIndex, items.size() - 1));
        PlaybackMediaItem item = items.get(index);
        prepare(item.getEpisodeId(), item.getUri(), item.getMimeType(), startPositionMs);
    }

    /**
     * 同步播放列表：队列变化后更新播放器的播放列表，不打断当前播放。
     *
     * @param items        播放列表
     * @param currentIndex 当前播放项下标
     */
    default void updatePlaylist(List<PlaybackMediaItem> items, int currentIndex) {
        // 默认不处理：测试替身无需感知播放列表。
    }

    /**
     * 设置播放器音量（0.0 ~ 1.0）。
     *
     * <p>用于音频焦点的 duck 场景：临时把音量压低到 20%。
     *
     * @param volume 音量比例
     */
    default void setVolume(float volume) {
        // 默认不处理。
    }

    /** 播放器当前播放项对应的剧集 id；没有播放项时返回 -1。 */
    default long getCurrentEpisodeId() {
        return -1L;
    }

    /** 播放器事件回调。 */
    interface Listener {

        /** 播放状态变化。 */
        void onStateChanged(int playbackState);

        /** 播放/暂停状态变化。 */
        void onIsPlayingChanged(boolean isPlaying);

        /** 位置不连续（跳转）。 */
        void onPositionDiscontinuity(long positionMs);

        /** 媒体播放结束。 */
        void onMediaEnded();

        /** 播放错误。 */
        void onError(PlaybackError error);

        /**
         * 播放器在播放列表内自动推进到下一项。
         *
         * @param episodeId 新的播放项对应的剧集 id
         */
        default void onMediaItemAdvanced(long episodeId) {
            // 默认不处理。
        }
    }
}
