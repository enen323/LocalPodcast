package com.localpodcast.feature.player;

import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.playback.PlayerGateway;

/**
 * 播放器测试替身：记录装载的媒体与播放参数，便于断言界面状态。
 */
public class TestPlayerGateway implements PlayerGateway {

    private Listener listener;
    private long episodeId;
    private String uri;
    private String mimeType;
    private long positionMs;
    private long durationMs;
    private boolean playing;
    private int state = STATE_IDLE;
    private float speed = 1.0f;
    private int volumeBoostDb;
    private boolean skipSilence;
    private int prepareCount;

    @Override
    public void prepare(long episodeId, String uri, String mimeType, long startPositionMs) {
        this.episodeId = episodeId;
        this.uri = uri;
        this.mimeType = mimeType;
        this.positionMs = startPositionMs;
        this.state = STATE_BUFFERING;
        this.prepareCount++;
    }

    @Override
    public void play() {
        playing = true;
    }

    @Override
    public void pause() {
        playing = false;
    }

    @Override
    public void stop() {
        playing = false;
        state = STATE_IDLE;
    }

    @Override
    public void seekTo(long positionMs) {
        this.positionMs = Math.max(0L, positionMs);
    }

    @Override
    public long getPositionMs() {
        return positionMs;
    }

    @Override
    public long getDurationMs() {
        return durationMs;
    }

    @Override
    public long getBufferedPositionMs() {
        return 0L;
    }

    @Override
    public boolean isPlaying() {
        return playing;
    }

    @Override
    public int getState() {
        return state;
    }

    @Override
    public void setSpeed(float value) {
        this.speed = value;
    }

    @Override
    public void setVolumeBoostDb(int gainDb) {
        this.volumeBoostDb = gainDb;
    }

    @Override
    public void setSkipSilence(boolean enabled) {
        this.skipSilence = enabled;
    }

    @Override
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** 触发状态变化。 */
    public void emitState(int newState) {
        state = newState;
        if (listener != null) {
            listener.onStateChanged(newState);
        }
    }

    /** 触发播放错误。 */
    public void emitError(PlaybackError error) {
        if (listener != null) {
            listener.onError(error);
        }
    }

    /** 设置媒体时长。 */
    public void setDurationMs(long value) {
        durationMs = value;
    }

    /** 设置播放位置。 */
    public void setPositionMs(long value) {
        positionMs = value;
    }

    /** 已装载的剧集 id。 */
    public long preparedEpisodeId() {
        return episodeId;
    }

    /** 已装载的地址。 */
    public String preparedUri() {
        return uri;
    }

    /** 已装载的 MIME 类型。 */
    public String preparedMimeType() {
        return mimeType;
    }

    /** 装载次数。 */
    public int prepareCount() {
        return prepareCount;
    }

    /** 当前倍速。 */
    public float speed() {
        return speed;
    }

    /** 音量增强增益。 */
    public int volumeBoostDb() {
        return volumeBoostDb;
    }

    /** 是否跳过静音。 */
    public boolean skipSilence() {
        return skipSilence;
    }
}
