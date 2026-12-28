package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.InboxItem;

import java.util.List;

/**
 * 新节目收件箱仓库接口。
 *
 * <p>收件箱只聚合「首次入库时间 ≥ 基线」且未归档的剧集，与播放进度/收藏独立。
 */
public interface InboxRepository {

    /** 观察收件箱列表；feedId 为 0 表示全部订阅，category 为 null 表示全部分类。 */
    LiveData<List<InboxItem>> observeInbox(long feedId, String category, int limit, int offset);

    /** 观察未读（未归档）条目数。 */
    LiveData<Integer> observeUnreadCount();

    /** 标记单条已读（归档）。 */
    void archive(long episodeId);

    /** 标记全部已读。 */
    void archiveAll();

    /** 恢复单条未读（撤销归档）。 */
    void restore(long episodeId);

    /** 设置收件箱基线时间戳（一次性起点选项与测试用）。 */
    void setBaseline(long timestamp);

    /** 读取收件箱基线时间戳；未配置时返回 0。 */
    long getBaseline();
}
