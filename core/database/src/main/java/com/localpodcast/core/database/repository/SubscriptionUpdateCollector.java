package com.localpodcast.core.database.repository;

import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.InboxFeedEpisode;
import com.localpodcast.core.model.SubscriptionUpdateSummary;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * 订阅更新通知的数据汇总：从收件箱未读条目中仅取开启了通知的订阅。
 */
@Singleton
public final class SubscriptionUpdateCollector {

    private final AppDatabase database;

    @Inject
    public SubscriptionUpdateCollector(AppDatabase database) {
        this.database = database;
    }

    /** 读取当前未读收件箱与每播客通知开关，生成摘要。 */
    public SubscriptionUpdateSummary collect() {
        Map<Long, String> notifyTitles = new HashMap<>();
        for (FeedEntity feed : database.feedDao().getNotifyEnabled()) {
            notifyTitles.put(feed.id, feed.title == null ? feed.url : feed.title);
        }
        return build(database.inboxDao().getUnreadFeedEpisodes(), notifyTitles);
    }

    /** 纯函数：仅汇总 notifyTitles 中的订阅，返回订阅数、剧集数与去重后的订阅标题。 */
    public static SubscriptionUpdateSummary build(List<InboxFeedEpisode> entries,
                                                  Map<Long, String> notifyTitles) {
        if (entries == null || notifyTitles == null || notifyTitles.isEmpty()) {
            return new SubscriptionUpdateSummary(0, 0, null);
        }
        Set<Long> feeds = new HashSet<>();
        List<String> titles = new ArrayList<>();
        int episodes = 0;
        for (InboxFeedEpisode entry : entries) {
            String title = notifyTitles.get(entry.feedId);
            if (title == null) {
                continue;
            }
            episodes++;
            if (feeds.add(entry.feedId)) {
                titles.add(title);
            }
        }
        return new SubscriptionUpdateSummary(feeds.size(), episodes, titles);
    }
}
