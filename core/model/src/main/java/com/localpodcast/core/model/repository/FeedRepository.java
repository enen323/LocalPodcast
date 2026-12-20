package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;

import java.util.List;

/**
 * 订阅仓库接口。
 *
 * <p>读操作返回 Room 的 LiveData（单一数据源），写操作由实现内部串行化到写队列。
 */
public interface FeedRepository {

    /** 观察全部订阅。 */
    LiveData<List<Feed>> observeFeeds();

    /** 观察指定分类下的订阅；分类为“未分类”时返回没有分类的订阅。 */
    LiveData<List<Feed>> observeFeedsByCategory(String category);

    /** 观察全部分类及其订阅数量（含“未分类”）。 */
    LiveData<List<Category>> observeCategories();

    /** 按 id 查询订阅（阻塞读）。 */
    Feed findFeedById(long feedId);

    /** 按规范化地址查询订阅（阻塞读）。 */
    Feed findFeedByUrl(String url);

    /**
     * 添加订阅：校验地址 → 抓取解析 → 写入本地。
     *
     * @param rawUrl 用户输入的地址
     * @return 添加结果（成功 / 重复 / 非法 / 失败）
     */
    SubscriptionResult subscribe(String rawUrl);

    /**
     * 取消订阅：级联删除订阅、剧集、进度、队列项与下载记录。
     *
     * @return 是否确实删除了订阅
     */
    boolean unsubscribe(long feedId);

    /** 刷新单个订阅（条件请求 + 增量写入）。 */
    RefreshResult refreshFeed(long feedId);

    /** 刷新全部参与后台更新的订阅。 */
    RefreshResult refreshAll();

    /** 设置订阅是否参与后台定时刷新。 */
    void setKeepUpdated(long feedId, boolean keepUpdated);

    /**
     * 更新订阅的播放偏好覆盖。
     *
     * <p>字段为 null 表示“跟随全局设置”。修改后立即作用于当前播放（若为该订阅下的剧集）。
     *
     * @param feedId      订阅 id
     * @param preferences 每订阅播放偏好
     */
    void updatePlaybackPreferences(long feedId, PlaybackPreferences preferences);

    /**
     * 读取订阅的播放偏好覆盖（阻塞读）；订阅不存在时返回 null。
     */
    PlaybackPreferences findPlaybackPreferences(long feedId);

    /**
     * 订阅下的剧集 id（取消订阅时用于取消相关下载任务）。
     */
    List<Long> getEpisodeIds(long feedId);

    /**
     * 观察订阅首页列表：订阅信息 + 未听数量 + 最近剧集时间。
     */
    LiveData<List<FeedSummary>> observeFeedSummaries();
}
