package com.localpodcast.core.download;

/**
 * 下载名额释放信号。
 *
 * <p>下载任务在拿不到并发名额时等待该信号：前一个任务结束后立刻唤醒等待者，
 * 让队列中的下一个任务立即开始，而不是等待 WorkManager 的退避周期。
 */
public final class DownloadSlotSignal {

    private final Object lock = new Object();

    /**
     * 等待名额释放。
     *
     * @param timeoutMs 最长等待时间（毫秒）
     * @return 收到信号返回 true；超时或被中断返回 false
     */
    public boolean await(long timeoutMs) {
        long deadline = System.currentTimeMillis() + Math.max(0L, timeoutMs);
        synchronized (lock) {
            long remaining = deadline - System.currentTimeMillis();
            while (remaining > 0L) {
                try {
                    lock.wait(remaining);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
                remaining = deadline - System.currentTimeMillis();
            }
        }
        return false;
    }

    /** 通知所有等待者：有名额释放。 */
    public void signalAll() {
        synchronized (lock) {
            lock.notifyAll();
        }
    }
}
