package com.localpodcast.core.common.concurrent;

import java.util.concurrent.Callable;

/**
 * 写队列抽象：所有写操作串行提交，避免并发写导致的竞争与半更新。
 *
 * <p>借鉴“读/写分离、写入串行化”的思路：Room 读走 DAO 的 LiveData，写统一进队列。
 */
public interface WriteQueue {

    /** 异步提交一个写任务。 */
    void submit(Runnable task);

    /**
     * 提交一个写任务并等待其完成。
     *
     * @return 任务返回值
     * @throws Exception 任务执行过程中的异常
     */
    <T> T submitAndWait(Callable<T> task) throws Exception;
}
