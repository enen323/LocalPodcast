package com.localpodcast.core.playback;

/**
 * 延时任务调度抽象：便于在测试中手动推进时间。
 */
public interface Scheduler {

    /** 延时执行任务。 */
    void postDelayed(Runnable task, long delayMs);

    /** 取消尚未执行的任务。 */
    void remove(Runnable task);
}
