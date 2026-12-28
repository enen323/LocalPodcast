package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 订阅更新通知的聚合摘要：仅统计开启了通知的订阅。
 */
public final class SubscriptionUpdateSummary {

    private final int feedCount;
    private final int episodeCount;
    private final List<String> feedTitles;

    public SubscriptionUpdateSummary(int feedCount, int episodeCount, List<String> feedTitles) {
        this.feedCount = feedCount;
        this.episodeCount = episodeCount;
        this.feedTitles = feedTitles == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(feedTitles));
    }

    public boolean isEmpty() {
        return feedCount <= 0 || episodeCount <= 0;
    }

    public int getFeedCount() {
        return feedCount;
    }

    public int getEpisodeCount() {
        return episodeCount;
    }

    public List<String> getFeedTitles() {
        return feedTitles;
    }

    /** 摘要标题，如「3 个订阅更新了 7 集」。 */
    public String title() {
        return feedCount + " 个订阅更新了 " + episodeCount + " 集";
    }

    /** 展开文案，列出各订阅标题。 */
    public String details() {
        return String.join("、", feedTitles);
    }
}
