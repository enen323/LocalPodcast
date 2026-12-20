package com.localpodcast.feature.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 统计页 ViewModel 单测：状态合并、自动刷新、清空历史与重置进度。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsViewModelTest {

    private static final long FIXED_NOW = 42L;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeStatsRepository statsRepository;
    private FakeProgressRepository progressRepository;
    private StatsViewModel viewModel;

    @Before
    public void setUp() {
        statsRepository = new FakeStatsRepository();
        progressRepository = new FakeProgressRepository();
        viewModel = new StatsViewModel(statsRepository, progressRepository, Runnable::run,
                () -> FIXED_NOW);
        // 观察状态：与界面一致，激活后各数据源的当前值才会合并进状态。
        viewModel.getState().observeForever(state -> { });
    }

    @Test
    public void loadingStartsDisabled() {
        assertFalse(Boolean.TRUE.equals(viewModel.getLoading().getValue()));
    }

    @Test
    public void refreshedAtComesFromInjectedClock() {
        assertEquals(Long.valueOf(FIXED_NOW), viewModel.getRefreshedAt().getValue());
    }

    @Test
    public void stateExposesSummaryRankingUnplayedAndHistory() {
        statsRepository.setSummary(new StatsSummary(60_000L, 120_000L, 300_000L, 7));
        statsRepository.setRanking(Arrays.asList(new FeedListeningStat(1L, "订阅", 120_000L)));
        statsRepository.setUnplayed(Arrays.asList(unplayedEpisode(2L)));
        statsRepository.setHistory(Arrays.asList(historyItem(3L)));

        StatsUiState state = viewModel.getState().getValue();

        assertNotNull(state);
        assertEquals(60_000L, state.getSummary().getTodayListenedMs());
        assertEquals(120_000L, state.getSummary().getLast7DaysListenedMs());
        assertEquals(300_000L, state.getSummary().getTotalListenedMs());
        assertEquals(7, state.getSummary().getListenedEpisodeCount());
        assertEquals(1, state.getFeedRanking().size());
        assertEquals(1, state.getUnplayedEpisodes().size());
        assertEquals(1, state.getHistory().size());
    }

    @Test
    public void stateRefreshesWhenTheRepositoryPublishesNewData() {
        statsRepository.setSummary(new StatsSummary(0L, 0L, 0L, 0));
        assertEquals(0L, viewModel.getState().getValue().getSummary().getTotalListenedMs());

        statsRepository.setSummary(new StatsSummary(10_000L, 20_000L, 30_000L, 1));

        StatsUiState state = viewModel.getState().getValue();
        assertEquals(30_000L, state.getSummary().getTotalListenedMs());
        assertEquals(1, state.getSummary().getListenedEpisodeCount());
    }

    @Test
    public void emptyStateIsUsedWhenNoDataIsAvailable() {
        StatsUiState state = viewModel.getState().getValue();

        assertNotNull(state);
        assertEquals(0L, state.getSummary().getTotalListenedMs());
        assertTrue(state.getFeedRanking().isEmpty());
        assertTrue(state.getUnplayedEpisodes().isEmpty());
        assertTrue(state.getHistory().isEmpty());
    }

    @Test
    public void clearHistoryIsDelegatedToTheRepository() {
        viewModel.clearHistory();

        assertEquals(1, statsRepository.clearHistoryCalls);
    }

    @Test
    public void resettingProgressIsDelegatedToTheProgressRepository() {
        viewModel.resetProgress(42L);

        assertEquals(1, progressRepository.resetEpisodeIds.size());
        assertEquals(Long.valueOf(42L), progressRepository.resetEpisodeIds.get(0));
    }

    @Test
    public void resettingProgressIsIgnoredForInvalidEpisodeIds() {
        viewModel.resetProgress(0L);
        viewModel.resetProgress(-1L);

        assertTrue(progressRepository.resetEpisodeIds.isEmpty());
    }

    @Test
    public void refreshingTheWindowIsDelegatedToTheRepository() {
        viewModel.refreshWindow();

        assertEquals(1, statsRepository.refreshWindowCalls);
    }

    private static UnplayedEpisode unplayedEpisode(long episodeId) {
        return new UnplayedEpisode(episodeId, "第 " + episodeId + " 期", 1L, "订阅",
                1_000L, 60_000L, 0L);
    }

    private static PlaybackHistoryItem historyItem(long episodeId) {
        List<PlaybackHistoryItem> items = new ArrayList<>();
        items.add(new PlaybackHistoryItem(episodeId, "第 " + episodeId + " 期", 1L, "订阅",
                1_000L, 60_000L, null, 2_000L, 1, 30_000L, 30_000L));
        return items.get(0);
    }
}
