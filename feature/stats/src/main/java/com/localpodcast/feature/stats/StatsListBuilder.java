package com.localpodcast.feature.stats;

import android.content.Context;
import android.content.res.Resources;

import java.util.ArrayList;
import java.util.List;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.UnplayedEpisode;

/**
 * 把界面状态转换成列表条目。
 *
 * <p>概览、未听与历史三个标签页共用同一个列表，因此条目构造集中在这里，
 * 便于单元测试直接断言条目顺序与空态。
 */
public final class StatsListBuilder {

    private StatsListBuilder() {
    }

    /**
     * 构造某个标签页的条目列表。
     *
     * @param tab     标签页
     * @param state   界面状态
     * @param context 上下文（用于读取文案资源）
     * @return 列表条目
     */
    public static List<StatsListItem> build(StatsTab tab, StatsUiState state, Context context) {
        Resources resources = context == null ? null : context.getResources();
        if (state == null) {
            state = StatsUiState.empty();
        }
        switch (tab) {
            case UNPLAYED:
                return buildUnplayed(state, resources);
            case HISTORY:
                return buildHistory(state, resources);
            case OVERVIEW:
            default:
                return buildOverview(state, resources);
        }
    }

    /** 概览页：摘要 + 收听排行。 */
    private static List<StatsListItem> buildOverview(StatsUiState state, Resources resources) {
        List<StatsListItem> items = new ArrayList<>();
        items.add(new StatsListItem.Summary(state.getSummary()));
        items.add(new StatsListItem.Section(text(resources, R.string.feature_stats_ranking_title),
                StatsListItem.SectionAction.NONE));
        List<FeedListeningStat> ranking = state.getFeedRanking();
        if (ranking.isEmpty()) {
            items.add(new StatsListItem.Empty(text(resources, R.string.feature_stats_ranking_empty)));
            return items;
        }
        for (FeedListeningStat stat : ranking) {
            items.add(new StatsListItem.FeedStat(stat));
        }
        return items;
    }

    /** 未听页：数量标题 + 剧集列表。 */
    private static List<StatsListItem> buildUnplayed(StatsUiState state, Resources resources) {
        List<StatsListItem> items = new ArrayList<>();
        List<UnplayedEpisode> episodes = state.getUnplayedEpisodes();
        items.add(new StatsListItem.Section(
                resources == null ? "" : resources.getString(
                        R.string.feature_stats_unplayed_title, episodes.size()),
                StatsListItem.SectionAction.NONE));
        if (episodes.isEmpty()) {
            items.add(new StatsListItem.Empty(text(resources, R.string.feature_stats_unplayed_empty)));
            return items;
        }
        for (UnplayedEpisode episode : episodes) {
            items.add(new StatsListItem.Unplayed(episode));
        }
        return items;
    }

    /** 历史页：标题（含清空入口） + 历史列表。 */
    private static List<StatsListItem> buildHistory(StatsUiState state, Resources resources) {
        List<StatsListItem> items = new ArrayList<>();
        items.add(new StatsListItem.Section(text(resources, R.string.feature_stats_history_title),
                StatsListItem.SectionAction.CLEAR_HISTORY));
        List<PlaybackHistoryItem> history = state.getHistory();
        if (history.isEmpty()) {
            items.add(new StatsListItem.Empty(text(resources, R.string.feature_stats_history_empty)));
            return items;
        }
        for (PlaybackHistoryItem item : history) {
            items.add(new StatsListItem.History(item));
        }
        return items;
    }

    private static String text(Resources resources, int id) {
        return resources == null ? "" : resources.getString(id);
    }
}
