package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.FeedSource;
import com.localpodcast.core.model.FeedSourceResult;

import java.util.List;

/**
 * 订阅多源管理接口。
 */
public interface FeedSourceRepository {

    /** 观察指定订阅的全部源（按优先级升序）。 */
    LiveData<List<FeedSource>> observeSources(long feedId);

    /** 阻塞读取指定订阅的全部源。 */
    List<FeedSource> getSources(long feedId);

    /** 添加并校验备用源（不创建新订阅）。 */
    FeedSourceResult addSource(long feedId, String rawUrl);

    /** 将指定源提升为主源并同步 feeds.url。 */
    boolean setPrimarySource(long feedId, long sourceId);

    /** 删除备用源（当前主源不可删除）。 */
    boolean removeSource(long feedId, long sourceId);

    /** 测试指定源的连通性并更新其状态。 */
    FeedSourceResult testSource(long feedId, long sourceId);
}
