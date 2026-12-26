package com.localpodcast.core.playback;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;

/**
 * 基于系统 {@link AudioManager} 的音频焦点申请器。
 *
 * <p>使用 {@link AudioFocusRequest}（API 26+）申请焦点；申请时设置
 * {@code willPauseWhenDucked=false}，由应用自己把音量压低到 20% 处理“ duck ”场景，
 * 从而与播放核心的焦点状态机保持一致。
 */
public final class AndroidAudioFocusRequester implements AudioFocusRequester {

    private final AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private OnFocusChangeListener listener;

    public AndroidAudioFocusRequester(Context context) {
        Context app = context == null ? null : context.getApplicationContext();
        this.audioManager = app == null
                ? null : (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
    }

    @Override
    public boolean requestFocus() {
        if (audioManager == null) {
            return false;
        }
        if (focusRequest == null) {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attributes)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(change -> {
                        OnFocusChangeListener current = listener;
                        if (current != null) {
                            current.onAudioFocusChange(change);
                        }
                    })
                    .build();
        }
        return audioManager.requestAudioFocus(focusRequest)
                == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @Override
    public void abandonFocus() {
        if (audioManager == null || focusRequest == null) {
            return;
        }
        audioManager.abandonAudioFocusRequest(focusRequest);
    }

    @Override
    public void setOnFocusChangeListener(OnFocusChangeListener newListener) {
        this.listener = newListener;
    }
}
