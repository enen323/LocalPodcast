package com.localpodcast.core.playback;

import android.media.AudioManager;

/**
 * 音频焦点状态机（纯逻辑，可单测）。
 *
 * <p>规则与验收项 BG-05 对应：
 * <ul>
 *   <li>永久丢失（其他播放器开始播放）→ 立即暂停，不再自动恢复；</li>
 *   <li>短暂丢失（来电、语音助手）→ 暂停，焦点恢复后仅当此前在播放时自动恢复；</li>
 *   <li>可 duck 场景 → 音量压低到 20%，恢复后还原；</li>
 *   <li>暂停状态不主动申请焦点。</li>
 * </ul>
 */
public final class AudioFocusController {

    /** duck 场景下的音量比例（20%）。 */
    public static final float DUCK_VOLUME = 0.2f;

    /** 正常音量。 */
    public static final float NORMAL_VOLUME = 1.0f;

    private final AudioFocusRequester requester;
    private boolean focusHeld;
    private boolean resumeOnGain;

    public AudioFocusController(AudioFocusRequester requester) {
        this.requester = requester;
    }

    /** 当前是否持有音频焦点。 */
    public boolean isFocusHeld() {
        return focusHeld;
    }

    /**
     * 开始播放前申请焦点。
     *
     * @return 是否获得焦点
     */
    public boolean requestFocus() {
        if (requester == null) {
            return true;
        }
        boolean granted = requester.requestFocus();
        focusHeld = granted;
        if (!granted) {
            resumeOnGain = false;
        }
        return granted;
    }

    /** 暂停或停止时释放焦点。 */
    public void abandonFocus() {
        if (requester != null) {
            requester.abandonFocus();
        }
        focusHeld = false;
        resumeOnGain = false;
    }

    /**
     * 处理一次焦点变化。
     *
     * @param change     取值与 {@code AudioManager.AUDIOFOCUS_*} 一致
     * @param wasPlaying 焦点变化前是否处于播放状态
     * @return 需要执行的动作
     */
    public FocusAction onFocusChange(int change, boolean wasPlaying) {
        if (change == AudioManager.AUDIOFOCUS_LOSS) {
            // 永久丢失：立即暂停且不再自动恢复，同时释放已申请的焦点。
            focusHeld = false;
            resumeOnGain = false;
            return FocusAction.pause(true);
        }
        if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            // 短暂丢失：暂停但保留焦点请求，等待系统回调恢复。
            resumeOnGain = wasPlaying;
            return FocusAction.pause(false);
        }
        if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            return FocusAction.volume(DUCK_VOLUME);
        }
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            boolean resume = resumeOnGain;
            resumeOnGain = false;
            focusHeld = true;
            if (resume) {
                return FocusAction.resume();
            }
            return FocusAction.volume(NORMAL_VOLUME);
        }
        return FocusAction.none();
    }

    /**
     * 焦点变化后需要执行的动作。
     */
    public static final class FocusAction {

        private static final FocusAction NONE = new FocusAction(false, false, null, false);

        private final boolean pause;
        private final boolean resume;
        private final Float volume;
        private final boolean releaseFocus;

        private FocusAction(boolean pause, boolean resume, Float volume, boolean releaseFocus) {
            this.pause = pause;
            this.resume = resume;
            this.volume = volume;
            this.releaseFocus = releaseFocus;
        }

        /** 无需处理。 */
        public static FocusAction none() {
            return NONE;
        }

        /** 需要暂停播放。 */
        public static FocusAction pause(boolean releaseFocus) {
            return new FocusAction(true, false, null, releaseFocus);
        }

        /** 需要恢复播放（焦点恢复且此前在播放）。 */
        public static FocusAction resume() {
            return new FocusAction(false, true, NORMAL_VOLUME, false);
        }

        /** 需要调整音量。 */
        public static FocusAction volume(float value) {
            return new FocusAction(false, false, value, false);
        }

        /** 是否需要暂停。 */
        public boolean isPause() {
            return pause;
        }

        /** 是否需要恢复播放。 */
        public boolean isResume() {
            return resume;
        }

        /** 目标音量；为 null 表示不调整音量。 */
        public Float getVolume() {
            return volume;
        }

        /** 是否需要释放音频焦点。 */
        public boolean shouldReleaseFocus() {
            return releaseFocus;
        }
    }
}
