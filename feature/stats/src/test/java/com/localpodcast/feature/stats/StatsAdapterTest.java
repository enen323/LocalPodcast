package com.localpodcast.feature.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.UnplayedEpisode;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.util.Collections;

/**
 * 统计页列表适配器单测：条目点击与操作的回调接线。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class StatsAdapterTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private RecordingListener listener;
    private StatsAdapter adapter;
    private ViewGroup parent;

    @Before
    public void setUp() {
        Context context = new ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
        listener = new RecordingListener();
        adapter = new StatsAdapter(context, listener);
        parent = new FrameLayout(context);
    }

    @Test
    public void clickingAnUnplayedItemRequestsPlayback() {
        UnplayedEpisode episode = new UnplayedEpisode(7L, "第 7 期", 1L, "订阅",
                1_000L, 60_000L, 0L);
        adapter.submitList(Collections.singletonList(new StatsListItem.Unplayed(episode)));

        bind(0).itemView.findViewById(R.id.unplayedContent).performClick();

        assertEquals(Long.valueOf(7L), listener.unplayedClicked);
    }

    @Test
    public void clickingResetOnAnUnplayedItemRequestsAReset() {
        UnplayedEpisode episode = new UnplayedEpisode(9L, "第 9 期", 1L, "订阅",
                1_000L, 60_000L, 5_000L);
        adapter.submitList(Collections.singletonList(new StatsListItem.Unplayed(episode)));

        bind(0).itemView.findViewById(R.id.unplayedReset).performClick();

        assertEquals(Long.valueOf(9L), listener.unplayedReset);
    }

    @Test
    public void clickingHistoryRequestsPlaybackWithTheLastPosition() {
        PlaybackHistoryItem item = new PlaybackHistoryItem(11L, "第 11 期", 1L, "订阅",
                1_000L, 60_000L, null, 2_000L, 2, 30_000L, 21_000L);
        adapter.submitList(Collections.singletonList(new StatsListItem.History(item)));

        bind(0).itemView.findViewById(R.id.historyPlay).performClick();

        assertNotNull(listener.historyPlayed);
        assertEquals(11L, listener.historyPlayed.getEpisodeId());
        assertEquals(21_000L, listener.historyPlayed.getLastPositionMs());
    }

    @Test
    public void clickingHistoryContentRequestsTheEpisodeDetail() {
        PlaybackHistoryItem item = new PlaybackHistoryItem(12L, "第 12 期", 1L, "订阅",
                1_000L, 60_000L, null, 2_000L, 1, 30_000L, 30_000L);
        adapter.submitList(Collections.singletonList(new StatsListItem.History(item)));

        bind(0).itemView.findViewById(R.id.historyContent).performClick();

        assertNotNull(listener.historyClicked);
        assertEquals(12L, listener.historyClicked.getEpisodeId());
    }

    @Test
    public void clickingTheSectionActionRequestsClearingTheHistory() {
        adapter.submitList(Collections.singletonList(new StatsListItem.Section("播放历史",
                StatsListItem.SectionAction.CLEAR_HISTORY)));

        View action = bind(0).itemView.findViewById(R.id.sectionAction);
        assertEquals(View.VISIBLE, action.getVisibility());
        action.performClick();

        assertEquals(1, listener.clearHistoryCalls);
    }

    /** 绑定指定位置的条目并返回 ViewHolder。 */
    private RecyclerView.ViewHolder bind(int position) {
        int viewType = adapter.getItemViewType(position);
        RecyclerView.ViewHolder holder = adapter.onCreateViewHolder(parent, viewType);
        adapter.onBindViewHolder(holder, position);
        return holder;
    }

    /** 记录交互的监听器。 */
    private static final class RecordingListener implements StatsAdapter.Listener {

        Long unplayedClicked;
        Long unplayedReset;
        PlaybackHistoryItem historyClicked;
        PlaybackHistoryItem historyPlayed;
        int clearHistoryCalls;

        @Override
        public void onUnplayedClicked(UnplayedEpisode episode) {
            unplayedClicked = episode.getEpisodeId();
        }

        @Override
        public void onUnplayedReset(UnplayedEpisode episode) {
            unplayedReset = episode.getEpisodeId();
        }

        @Override
        public void onHistoryClicked(PlaybackHistoryItem item) {
            historyClicked = item;
        }

        @Override
        public void onHistoryPlay(PlaybackHistoryItem item) {
            historyPlayed = item;
        }

        @Override
        public void onClearHistory() {
            clearHistoryCalls++;
        }
    }
}
