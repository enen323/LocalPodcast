package com.localpodcast.core.model.repository;

import com.localpodcast.core.model.RefreshInterval;

/**
 * 应用设置仓库接口（DataStore 存储）。
 */
public interface SettingsRepository {

    /** 读取后台自动刷新间隔。 */
    RefreshInterval getRefreshInterval();

    /** 写入后台自动刷新间隔。 */
    void setRefreshInterval(RefreshInterval interval);
}
