package com.localpodcast.core.common.concurrent;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/**
 * 单飞（single-flight）执行器：同一个 key 并发调用时只真正执行一次，其余调用等待同一次结果。
 *
 * <p>用于“同一订阅并发刷新只发一次请求”的场景。
 *
 * @param <K> 去重键
 * @param <V> 执行结果
 */
public final class SingleFlight<K, V> {

    private final Map<K, FutureTask<V>> inFlight = new ConcurrentHashMap<>();

    /**
     * 执行任务；若同一 key 已有任务在执行，则等待其结果。
     *
     * @return 任务结果
     * @throws Exception 任务抛出的异常（原始异常会透传给所有等待者）
     */
    public V run(K key, Callable<V> action) throws Exception {
        FutureTask<V> task = new FutureTask<>(action);
        FutureTask<V> existing = inFlight.putIfAbsent(key, task);
        if (existing != null) {
            return await(existing);
        }
        try {
            task.run();
            return await(task);
        } finally {
            inFlight.remove(key, task);
        }
    }

    private static <V> V await(FutureTask<V> task) throws Exception {
        try {
            return task.get();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw e;
        }
    }
}
