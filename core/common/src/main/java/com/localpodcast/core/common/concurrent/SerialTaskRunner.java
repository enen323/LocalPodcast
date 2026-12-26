package com.localpodcast.core.common.concurrent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * 基于单线程 {@link ExecutorService} 的后台任务执行器。
 *
 * <p>单线程保证同一 ViewModel 内的任务按提交顺序执行；线程为守护线程，不阻塞进程退出。
 */
public final class SerialTaskRunner implements TaskRunner {

    private final ExecutorService executor;

    public SerialTaskRunner() {
        this(Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "podcast-task-runner");
                thread.setDaemon(true);
                return thread;
            }
        }));
    }

    public SerialTaskRunner(ExecutorService executor) {
        this.executor = executor;
    }

    @Override
    public void execute(Runnable task) {
        executor.execute(task);
    }

    /** 关闭底层线程池。 */
    public void shutdown() {
        executor.shutdown();
    }
}
