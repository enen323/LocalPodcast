package com.localpodcast.feature.episodes;

import android.os.Handler;
import android.os.Looper;

/**
 * 搜索输入防抖：停止输入 {@link #DEFAULT_DELAY_MS} 毫秒后才真正发起查询。
 */
public final class SearchDebouncer {

    /** 防抖间隔（毫秒）。 */
    public static final long DEFAULT_DELAY_MS = 300L;

    private final Handler handler;
    private final long delayMs;
    private Runnable pending;

    public SearchDebouncer() {
        this(new Handler(Looper.getMainLooper()), DEFAULT_DELAY_MS);
    }

    public SearchDebouncer(Handler handler, long delayMs) {
        this.handler = handler;
        this.delayMs = delayMs;
    }

    /**
     * 安排一次延迟执行；新的调用会取消上一次尚未执行的调用。
     */
    public void schedule(Runnable task) {
        cancel();
        pending = task;
        handler.postDelayed(task, delayMs);
    }

    /**
     * 取消尚未执行的调用。
     */
    public void cancel() {
        if (pending != null) {
            handler.removeCallbacks(pending);
            pending = null;
        }
    }
}
