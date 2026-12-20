package com.localpodcast.core.playback;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;

import androidx.core.content.ContextCompat;

/**
 * 耳机断开（becoming noisy）接收器。
 *
 * <p>拔掉有线耳机或断开蓝牙耳机时系统会广播
 * {@link AudioManager#ACTION_AUDIO_BECOMING_NOISY}，此时应立即暂停播放，
 * 并且重新连接后不自动恢复（验收项 BG-06）。
 */
public final class BecomingNoisyReceiver extends BroadcastReceiver {

    /** 耳机断开回调。 */
    public interface Listener {

        /** 收到耳机断开事件。 */
        void onBecomingNoisy();
    }

    private final Listener listener;

    public BecomingNoisyReceiver(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null
                && !AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) {
            return;
        }
        if (listener != null) {
            listener.onBecomingNoisy();
        }
    }

    /** 注册监听；系统广播使用 NOT_EXPORTED 即可。 */
    public void register(Context context) {
        if (context == null) {
            return;
        }
        IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        try {
            ContextCompat.registerReceiver(context, this, filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED);
        } catch (RuntimeException ignored) {
            // 部分系统上动态注册可能失败，忽略即可，不影响播放主流程。
        }
    }

    /** 注销监听。 */
    public void unregister(Context context) {
        if (context == null) {
            return;
        }
        try {
            context.unregisterReceiver(this);
        } catch (RuntimeException ignored) {
            // 未注册时注销会抛异常，忽略。
        }
    }
}
