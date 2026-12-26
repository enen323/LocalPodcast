package com.localpodcast.core.common.concurrent;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * 基于单线程 {@link ExecutorService} 的写队列实现。
 *
 * <p>可在测试中注入自定义的 {@link ExecutorService}（例如同步执行）以便断言写入顺序。
 */
public final class SerialWriteQueue implements WriteQueue {

    private final ExecutorService executor;

    public SerialWriteQueue() {
        this(Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "podcast-writer");
                thread.setDaemon(true);
                return thread;
            }
        }));
    }

    public SerialWriteQueue(ExecutorService executor) {
        this.executor = executor;
    }

    @Override
    public void submit(Runnable task) {
        executor.execute(task);
    }

    @Override
    public <T> T submitAndWait(Callable<T> task) throws Exception {
        Future<T> future = executor.submit(task);
        return future.get();
    }

    /** 关闭底层线程池。 */
    public void shutdown() {
        executor.shutdown();
        try {
            executor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
