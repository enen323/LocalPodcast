package com.localpodcast.core.model.repository;

/**
 * 订阅更新通知的全局设置（每播客开关存在 {@code feeds.notify_enabled}）。
 */
public interface SubscriptionNotificationSettingsRepository {

    /** 全局订阅更新通知开关，默认开启。 */
    boolean isSubscriptionNotificationsEnabled();

    /** 设置全局订阅更新通知开关。 */
    void setSubscriptionNotificationsEnabled(boolean enabled);
}
