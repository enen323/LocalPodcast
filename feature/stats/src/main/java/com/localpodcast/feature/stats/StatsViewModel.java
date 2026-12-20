package com.localpodcast.feature.stats;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.StatsRepository;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 统计页 ViewModel：合并统计概览、订阅排行、未听列表与播放历史。
 *
 * <p>数据全部来自 Room 的 LiveData，因此播放结束、取消订阅或重置进度后，
 * 统计页回到前台时自动刷新，不需要手动拉取。
 */
@HiltViewModel
public class StatsViewModel extends ViewModel {

    private final StatsRepository statsRepository;
    private final PlaybackProgressRepository progressRepository;
    private final TaskRunner taskRunner;
    private final Clock clock;

    private final MediatorLiveData<StatsUiState> state =
            new MediatorLiveData<>(StatsUiState.empty());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Long> refreshedAt = new MutableLiveData<>();

    private StatsSummary summary = StatsSummary.empty();
    private List<FeedListeningStat> feedRanking;
    private List<UnplayedEpisode> unplayedEpisodes;
    private List<PlaybackHistoryItem> history;
    private boolean pending;

    @Inject
    public StatsViewModel(StatsRepository statsRepository,
                          PlaybackProgressRepository progressRepository,
                          TaskRunner taskRunner,
                          Clock clock) {
        this.statsRepository = statsRepository;
        this.progressRepository = progressRepository;
        this.taskRunner = taskRunner;
        this.clock = clock;
        refreshedAt.setValue(clock.nowMillis());
        observeSources();
    }

    /** 统计页界面状态。 */
    public LiveData<StatsUiState> getState() {
        return state;
    }

    /** 是否仍在加载。 */
    public LiveData<Boolean> getLoading() {
        return loading;
    }

    /** 最近一次刷新时间。 */
    public LiveData<Long> getRefreshedAt() {
        return refreshedAt;
    }

    /**
     * 页面回到前台时调用：跨天后重新计算"今日 / 近 7 日"的时间窗口。
     */
    public void refreshWindow() {
        statsRepository.refreshWindow();
        refreshedAt.setValue(clock.nowMillis());
    }

    /**
     * 清空播放历史：只移除会话记录，累计统计与已听剧集数保持不变。
     */
    public void clearHistory() {
        taskRunner.execute(() -> {
            statsRepository.clearHistory();
            refreshedAt.postValue(clock.nowMillis());
        });
    }

    /**
     * 重置剧集进度：位置归零并标记为未完成，剧集会重新出现在未听列表中。
     *
     * @param episodeId 剧集 id
     */
    public void resetProgress(long episodeId) {
        if (episodeId <= 0L) {
            return;
        }
        taskRunner.execute(() -> progressRepository.reset(episodeId));
    }

    /** 订阅统计数据。 */
    private void observeSources() {
        state.addSource(statsRepository.observeSummary(), value -> {
            summary = value == null ? StatsSummary.empty() : value;
            publish();
        });
        state.addSource(statsRepository.observeFeedRanking(), value -> {
            feedRanking = value;
            publish();
        });
        state.addSource(statsRepository.observeUnplayedEpisodes(), value -> {
            unplayedEpisodes = value;
            publish();
        });
        state.addSource(statsRepository.observeHistory(), value -> {
            history = value;
            publish();
        });
    }

    /** 合并各数据源并发布状态。 */
    private void publish() {
        boolean complete = summary != null && feedRanking != null && unplayedEpisodes != null
                && history != null;
        if (!complete) {
            if (!pending) {
                pending = true;
                loading.setValue(Boolean.TRUE);
            }
            return;
        }
        pending = false;
        loading.setValue(Boolean.FALSE);
        state.setValue(new StatsUiState(summary, feedRanking, unplayedEpisodes, history, false));
    }
}
