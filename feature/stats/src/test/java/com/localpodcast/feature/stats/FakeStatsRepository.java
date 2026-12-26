package com.localpodcast.feature.stats;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;
import com.localpodcast.core.model.repository.StatsRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 统计仓库替身：数据可注入，并记录清空历史等操作。
 */
public final class FakeStatsRepository implements StatsRepository {

    private final MutableLiveData<StatsSummary> summary =
            new MutableLiveData<>(StatsSummary.empty());
    private final MutableLiveData<List<FeedListeningStat>> ranking =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<UnplayedEpisode>> unplayed =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<PlaybackHistoryItem>> history =
            new MutableLiveData<>(new ArrayList<>());

    /** 清空历史的调用次数。 */
    public int clearHistoryCalls;

    /** 刷新时间窗口的调用次数。 */
    public int refreshWindowCalls;

    /** 最近一次记录的会话。 */
    public ListeningSession lastSession;

    @Override
    public void recordSession(ListeningSession session, long feedId, String feedTitle,
                              Map<Long, Long> dailyListenedMs) {
        lastSession = session;
    }

    @Override
    public LiveData<StatsSummary> observeSummary() {
        return summary;
    }

    @Override
    public LiveData<List<FeedListeningStat>> observeFeedRanking() {
        return ranking;
    }

    @Override
    public LiveData<List<UnplayedEpisode>> observeUnplayedEpisodes() {
        return unplayed;
    }

    @Override
    public LiveData<List<PlaybackHistoryItem>> observeHistory() {
        return history;
    }

    @Override
    public StatsSummary findSummary() {
        return summary.getValue();
    }

    @Override
    public void clearHistory() {
        clearHistoryCalls++;
        history.setValue(new ArrayList<>());
    }

    @Override
    public void refreshWindow() {
        refreshWindowCalls++;
    }

    /** 设置统计概览。 */
    public void setSummary(StatsSummary value) {
        summary.setValue(value);
    }

    /** 设置订阅收听排行。 */
    public void setRanking(List<FeedListeningStat> value) {
        ranking.setValue(value);
    }

    /** 设置未听列表。 */
    public void setUnplayed(List<UnplayedEpisode> value) {
        unplayed.setValue(value);
    }

    /** 设置播放历史。 */
    public void setHistory(List<PlaybackHistoryItem> value) {
        history.setValue(value);
    }
}
