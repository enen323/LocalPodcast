package com.localpodcast.feature.stats;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.UnplayedEpisode;
import com.localpodcast.feature.stats.databinding.ItemStatsEmptyBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsFeedBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsHistoryBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsSectionBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsSummaryBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsUnplayedBinding;

import java.text.DateFormat;
import java.util.Date;

/**
 * 统计页列表适配器：概览、未听与历史三个标签页共用。
 */
public final class StatsAdapter extends ListAdapter<StatsListItem, RecyclerView.ViewHolder> {

    /** 列表交互回调。 */
    public interface Listener {

        /** 点击未听剧集：立即播放。 */
        void onUnplayedClicked(UnplayedEpisode episode);

        /** 重置未听剧集的进度。 */
        void onUnplayedReset(UnplayedEpisode episode);

        /** 点击历史条目：进入剧集详情。 */
        void onHistoryClicked(PlaybackHistoryItem item);

        /** 继续播放历史条目。 */
        void onHistoryPlay(PlaybackHistoryItem item);

        /** 清空播放历史。 */
        void onClearHistory();
    }

    private final Listener listener;
    private final Context context;

    public StatsAdapter(Context context, Listener listener) {
        super(DIFF);
        this.context = context;
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).getType().ordinal();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        StatsListItem.Type type = StatsListItem.Type.values()[viewType];
        switch (type) {
            case SUMMARY:
                return new SummaryHolder(ItemStatsSummaryBinding.inflate(inflater, parent, false));
            case SECTION:
                return new SectionHolder(ItemStatsSectionBinding.inflate(inflater, parent, false));
            case FEED_STAT:
                return new FeedHolder(ItemStatsFeedBinding.inflate(inflater, parent, false));
            case UNPLAYED:
                return new UnplayedHolder(ItemStatsUnplayedBinding.inflate(inflater, parent, false));
            case HISTORY:
                return new HistoryHolder(ItemStatsHistoryBinding.inflate(inflater, parent, false));
            case EMPTY:
            default:
                return new EmptyHolder(ItemStatsEmptyBinding.inflate(inflater, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        StatsListItem item = getItem(position);
        if (holder instanceof SummaryHolder) {
            ((SummaryHolder) holder).bind((StatsListItem.Summary) item);
        } else if (holder instanceof SectionHolder) {
            ((SectionHolder) holder).bind((StatsListItem.Section) item);
        } else if (holder instanceof FeedHolder) {
            ((FeedHolder) holder).bind((StatsListItem.FeedStat) item);
        } else if (holder instanceof UnplayedHolder) {
            ((UnplayedHolder) holder).bind((StatsListItem.Unplayed) item);
        } else if (holder instanceof HistoryHolder) {
            ((HistoryHolder) holder).bind((StatsListItem.History) item);
        } else if (holder instanceof EmptyHolder) {
            ((EmptyHolder) holder).bind((StatsListItem.Empty) item);
        }
    }

    // ------------------------------------------------------------ ViewHolder

    /** 概览摘要。 */
    final class SummaryHolder extends RecyclerView.ViewHolder {

        private final ItemStatsSummaryBinding binding;

        SummaryHolder(ItemStatsSummaryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(StatsListItem.Summary item) {
            com.localpodcast.core.model.StatsSummary summary = item.getSummary();
            binding.todayValue.setText(StatsDurationFormat.format(context,
                    summary.getTodayListenedMs()));
            binding.last7DaysValue.setText(StatsDurationFormat.format(context,
                    summary.getLast7DaysListenedMs()));
            binding.totalValue.setText(StatsDurationFormat.format(context,
                    summary.getTotalListenedMs()));
            binding.listenedCount.setText(context.getString(
                    R.string.feature_stats_listened_count, summary.getListenedEpisodeCount()));
        }
    }

    /** 分区标题。 */
    final class SectionHolder extends RecyclerView.ViewHolder {

        private final ItemStatsSectionBinding binding;

        SectionHolder(ItemStatsSectionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(StatsListItem.Section item) {
            binding.sectionTitle.setText(item.getTitle());
            if (item.getAction() == StatsListItem.SectionAction.CLEAR_HISTORY) {
                binding.sectionAction.setVisibility(View.VISIBLE);
                binding.sectionAction.setText(R.string.feature_stats_clear_history);
                binding.sectionAction.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onClearHistory();
                    }
                });
            } else {
                binding.sectionAction.setVisibility(View.GONE);
                binding.sectionAction.setOnClickListener(null);
            }
        }
    }

    /** 订阅收听排行。 */
    final class FeedHolder extends RecyclerView.ViewHolder {

        private final ItemStatsFeedBinding binding;

        FeedHolder(ItemStatsFeedBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(StatsListItem.FeedStat item) {
            com.localpodcast.core.model.FeedListeningStat stat = item.getStat();
            String title = stat.getFeedTitle();
            binding.feedTitle.setText(title == null || title.trim().isEmpty() ? "" : title);
            binding.feedDuration.setText(StatsDurationFormat.format(context, stat.getListenedMs()));
        }
    }

    /** 未听剧集。 */
    final class UnplayedHolder extends RecyclerView.ViewHolder {

        private final ItemStatsUnplayedBinding binding;

        UnplayedHolder(ItemStatsUnplayedBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(StatsListItem.Unplayed item) {
            UnplayedEpisode episode = item.getEpisode();
            binding.unplayedTitle.setText(episode.getTitle() == null ? "" : episode.getTitle());
            binding.unplayedMeta.setText(metaOf(episode.getFeedTitle(), episode.getPublishedAt()));
            binding.unplayedContent.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onUnplayedClicked(episode);
                }
            });
            binding.unplayedReset.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onUnplayedReset(episode);
                }
            });
        }
    }

    /** 播放历史。 */
    final class HistoryHolder extends RecyclerView.ViewHolder {

        private final ItemStatsHistoryBinding binding;

        HistoryHolder(ItemStatsHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(StatsListItem.History item) {
            PlaybackHistoryItem history = item.getItem();
            binding.historyTitle.setText(history.getTitle() == null ? "" : history.getTitle());
            binding.historyMeta.setText(context.getString(R.string.feature_stats_history_meta,
                    history.getFeedTitle() == null ? "" : history.getFeedTitle(),
                    context.getString(R.string.feature_stats_play_count, history.getSessionCount()),
                    StatsDurationFormat.format(context, history.getTotalListenedMs())));
            binding.historyContent.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onHistoryClicked(history);
                }
            });
            binding.historyPlay.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onHistoryPlay(history);
                }
            });
        }
    }

    /** 空状态。 */
    final class EmptyHolder extends RecyclerView.ViewHolder {

        private final ItemStatsEmptyBinding binding;

        EmptyHolder(ItemStatsEmptyBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(StatsListItem.Empty item) {
            binding.emptyText.setText(item.getMessage());
        }
    }

    /** 剧集副信息：订阅标题与发布日期。 */
    private String metaOf(String feedTitle, Long publishedAt) {
        String feed = feedTitle == null ? "" : feedTitle;
        String date = publishedAt == null || publishedAt <= 0L ? "" :
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(publishedAt));
        if (feed.isEmpty()) {
            return date;
        }
        if (date.isEmpty()) {
            return feed;
        }
        return context.getString(R.string.feature_stats_meta, feed, date);
    }

    /** DiffUtil：条目身份用稳定标识，内容用相等性。 */
    private static final DiffUtil.ItemCallback<StatsListItem> DIFF =
            new DiffUtil.ItemCallback<StatsListItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull StatsListItem oldItem,
                                               @NonNull StatsListItem newItem) {
                    return oldItem.getType() == newItem.getType()
                            && oldItem.stableId().equals(newItem.stableId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull StatsListItem oldItem,
                                                  @NonNull StatsListItem newItem) {
                    return oldItem.equals(newItem);
                }
            };
}
