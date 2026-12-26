package com.localpodcast.core.playback;

/**
 * 音频焦点申请抽象。
 *
 * <p>把系统 {@code AudioManager} 的焦点申请/释放与焦点变化回调从播放核心中剥离，
 * 便于在单元测试中用替身驱动焦点状态机。
 */
public interface AudioFocusRequester {

    /**
     * 申请音频焦点。
     *
     * @return 是否获得焦点
     */
    boolean requestFocus();

    /** 释放已申请的音频焦点。 */
    void abandonFocus();

    /**
     * 设置焦点变化回调；传 null 表示解除回调。
     *
     * @param listener 焦点变化监听器
     */
    void setOnFocusChangeListener(OnFocusChangeListener listener);

    /** 音频焦点变化回调。 */
    interface OnFocusChangeListener {

        /**
         * 焦点变化。
         *
         * @param change 取值与 {@code AudioManager.AUDIOFOCUS_*} 一致
         */
        void onAudioFocusChange(int change);
    }
}
