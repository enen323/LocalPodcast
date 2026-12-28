package com.localpodcast.core.model.repository;

/**
 * 订阅更新通知的发布契约（由宿主应用实现系统通知与权限处理）。
 */
public interface SubscriptionUpdateNotifier {

    /** 汇总开启通知的订阅更新并发布一条不刷屏的摘要通知。 */
    void notifySubscriptionUpdates();
}
