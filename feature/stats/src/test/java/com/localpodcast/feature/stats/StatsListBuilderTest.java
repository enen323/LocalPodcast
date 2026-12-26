package com.localpodcast.feature.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 统计页条目构造单测：三个标签页的条目顺序与空态。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class StatsListBuilderTest {

    @Test
    public void overviewShowsSummaryAndRanking() {
        StatsUiState state = new StatsUiState(new StatsSummary(1_000L, 2_000L, 3_000L, 4),
                Arrays.asList(new FeedListeningStat(1L, "订阅甲", 2_000L),
                        new FeedListeningStat(2L, "订阅乙", 1_000L)),
                Collections.emptyList(), Collections.emptyList(), false);

        List<StatsListItem> items = StatsListBuilder.build(StatsTab.OVERVIEW, state, context());

        assertEquals(4, items.size());
        assertEquals(StatsListItem.Type.SUMMARY, items.get(0).getType());
        assertEquals(StatsListItem.Type.SECTION, items.get(1).getType());
        assertEquals(StatsListItem.Type.FEED_STAT, items.get(2).getType());
        assertEquals(StatsListItem.Type.FEED_STAT, items.get(3).getType());
        assertEquals("订阅甲",
                ((StatsListItem.FeedStat) items.get(2)).getStat().getFeedTitle());
    }

    @Test
    public void overviewShowsEmptyStateWithoutRanking() {
        StatsUiState state = StatsUiState.empty();

        List<StatsListItem> items = StatsListBuilder.build(StatsTab.OVERVIEW, state, context());

        assertEquals(3, items.size());
        assertEquals(StatsListItem.Type.EMPTY, items.get(2).getType());
    }

    @Test
    public void unplayedTabShowsCountAndEpisodes() {
        List<UnplayedEpisode> episodes = new ArrayList<>();
        episodes.add(new UnplayedEpisode(1L, "第 1 期", 1L, "订阅", 1_000L, 60_000L, 0L));
        episodes.add(new UnplayedEpisode(2L, "第 2 期", 1L, "订阅", 2_000L, 60_000L, 0L));
        StatsUiState state = new StatsUiState(StatsSummary.empty(), Collections.emptyList(),
                episodes, Collections.emptyList(), false);

        List<StatsListItem> items = StatsListBuilder.build(StatsTab.UNPLAYED, state, context());

        assertEquals(3, items.size());
        assertEquals(StatsListItem.Type.SECTION, items.get(0).getType());
        assertEquals(StatsListItem.Type.UNPLAYED, items.get(1).getType());
        assertEquals(StatsListItem.Type.UNPLAYED, items.get(2).getType());
    }

    @Test
    public void unplayedTabShowsEmptyStateWithoutEpisodes() {
        StatsUiState state = StatsUiState.empty();

        List<StatsListItem> items = StatsListBuilder.build(StatsTab.UNPLAYED, state, context());

        assertEquals(2, items.size());
        assertEquals(StatsListItem.Type.EMPTY, items.get(1).getType());
    }

    @Test
    public void historyTabOffersTheClearAction() {
        List<PlaybackHistoryItem> history = new ArrayList<>();
        history.add(new PlaybackHistoryItem(1L, "第 1 期", 1L, "订阅", 1_000L, 60_000L, null,
                2_000L, 3, 30_000L, 30_000L));
        StatsUiState state = new StatsUiState(StatsSummary.empty(), Collections.emptyList(),
                Collections.emptyList(), history, false);

        List<StatsListItem> items = StatsListBuilder.build(StatsTab.HISTORY, state, context());

        assertEquals(2, items.size());
        assertEquals(StatsListItem.Type.SECTION, items.get(0).getType());
        assertEquals(StatsListItem.SectionAction.CLEAR_HISTORY,
                ((StatsListItem.Section) items.get(0)).getAction());
        assertEquals(StatsListItem.Type.HISTORY, items.get(1).getType());
    }

    @Test
    public void historyTabShowsEmptyStateWithoutSessions() {
        StatsUiState state = StatsUiState.empty();

        List<StatsListItem> items = StatsListBuilder.build(StatsTab.HISTORY, state, context());

        assertEquals(2, items.size());
        assertEquals(StatsListItem.Type.EMPTY, items.get(1).getType());
    }

    @Test
    public void nullStateFallsBackToTheEmptyState() {
        List<StatsListItem> items = StatsListBuilder.build(StatsTab.OVERVIEW, null, context());

        assertTrue(items.size() >= 2);
        assertEquals(StatsListItem.Type.SUMMARY, items.get(0).getType());
    }

    private static Context context() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
