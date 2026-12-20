package com.localpodcast.core.common.concurrent;

/**
 * 后台任务执行器：把耗时工作放到后台线程执行。
 *
 * <p>界面层（ViewModel）用它做网络请求、数据库写入与文件读写，避免阻塞主线程。
 */
public interface TaskRunner {

    /** 在后台线程执行任务。 */
    void execute(Runnable task);
}
