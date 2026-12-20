package com.localpodcast.core.playback;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Executor;

/**
 * 主线程执行器：把任务投递到主线程，保证播放器调用发生在应用主线程。
 */
public final class MainThreadExecutor implements Executor {

    private final Handler handler;

    public MainThreadExecutor() {
        this(new Handler(Looper.getMainLooper()));
    }

    public MainThreadExecutor(Handler handler) {
        this.handler = handler;
    }

    @Override
    public void execute(Runnable command) {
        if (command == null) {
            return;
        }
        handler.post(command);
    }
}
