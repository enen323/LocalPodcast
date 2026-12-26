package com.localpodcast.core.playback;

import android.os.Handler;
import android.os.Looper;

/**
 * 基于主线程 {@link Handler} 的调度实现。
 */
public final class HandlerScheduler implements Scheduler {

    private final Handler handler;

    public HandlerScheduler() {
        this(new Handler(Looper.getMainLooper()));
    }

    public HandlerScheduler(Handler handler) {
        this.handler = handler;
    }

    @Override
    public void postDelayed(Runnable task, long delayMs) {
        handler.postDelayed(task, delayMs);
    }

    @Override
    public void remove(Runnable task) {
        handler.removeCallbacks(task);
    }
}
