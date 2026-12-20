package com.localpodcast.feature.stats;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

import java.util.Collections;
import java.util.List;

/**
 * 统计页界面状态（不可变）。
 */
public final class StatsUiState {

    private final StatsSummary summary;
    private final List<FeedListeningStat> feedRanking;
    private final List<UnplayedEpisode> unplayedEpisodes;
    private final List<PlaybackHistoryItem> history;
    private final boolean loading;

    public StatsUiState(StatsSummary summary, List<FeedListeningStat> feedRanking,
                        List<UnplayedEpisode> unplayedEpisodes,
                        List<PlaybackHistoryItem> history, boolean loading) {
        this.summary = summary == null ? StatsSummary.empty() : summary;
        this.feedRanking = feedRanking == null
                ? Collections.emptyList() : Collections.unmodifiableList(feedRanking);
        this.unplayedEpisodes = unplayedEpisodes == null
                ? Collections.emptyList() : Collections.unmodifiableList(unplayedEpisodes);
        this.history = history == null
                ? Collections.emptyList() : Collections.unmodifiableList(history);
        this.loading = loading;
    }

    /** 空状态：全部为 0 与空列表。 */
    public static StatsUiState empty() {
        return new StatsUiState(StatsSummary.empty(), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), false);
    }

    /** 统计概览。 */
    public StatsSummary getSummary() {
        return summary;
    }

    /** 订阅收听排行。 */
    public List<FeedListeningStat> getFeedRanking() {
        return feedRanking;
    }

    /** 未听列表。 */
    public List<UnplayedEpisode> getUnplayedEpisodes() {
        return unplayedEpisodes;
    }

    /** 播放历史。 */
    public List<PlaybackHistoryItem> getHistory() {
        return history;
    }

    /** 是否仍在加载。 */
    public boolean isLoading() {
        return loading;
    }
}
