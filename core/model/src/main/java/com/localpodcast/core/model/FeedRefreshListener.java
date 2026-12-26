package com.localpodcast.core.model;

/**
 * 订阅刷新完成回调。
 *
 * <p>自动下载在刷新完成后触发评估，由下载模块实现该回调并注册到订阅仓库，
 * 避免数据库模块直接依赖下载模块。
 */
public interface FeedRefreshListener {

    /**
     * 某个订阅刷新完成。
     *
     * @param feedId 订阅 id
     */
    void onFeedRefreshed(long feedId);
}
