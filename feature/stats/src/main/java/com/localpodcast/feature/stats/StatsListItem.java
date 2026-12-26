package com.localpodcast.feature.stats;

import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

/**
 * 统计页列表条目（不可变）。
 *
 * <p>统计页按标签页展示概览、未听列表与播放历史，三者共用同一个列表适配器，
 * 因此条目用统一的基类表示，便于 DiffUtil 区分条目身份与内容。
 */
public abstract class StatsListItem {

    /** 条目类型。 */
    public enum Type {
        /** 概览：今日 / 近 7 日 / 累计时长与已听剧集数。 */
        SUMMARY,
        /** 分区标题。 */
        SECTION,
        /** 订阅收听排行条目。 */
        FEED_STAT,
        /** 未听剧集条目。 */
        UNPLAYED,
        /** 播放历史条目。 */
        HISTORY,
        /** 空状态。 */
        EMPTY
    }

    /** 分区标题支持的操作。 */
    public enum SectionAction {
        /** 无操作。 */
        NONE,
        /** 清空播放历史。 */
        CLEAR_HISTORY
    }

    private final Type type;

    protected StatsListItem(Type type) {
        this.type = type;
    }

    /** 条目类型。 */
    public Type getType() {
        return type;
    }

    /**
     * 条目身份：用于 DiffUtil 判断"是不是同一条"。
     *
     * <p>同类型条目必须给出互不相同的身份。
     */
    public abstract String stableId();

    // ------------------------------------------------------------ 具体条目

    /** 概览摘要。 */
    public static final class Summary extends StatsListItem {

        private final StatsSummary summary;

        public Summary(StatsSummary summary) {
            super(Type.SUMMARY);
            this.summary = summary == null ? StatsSummary.empty() : summary;
        }

        /** 统计数据。 */
        public StatsSummary getSummary() {
            return summary;
        }

        @Override
        public String stableId() {
            return "summary";
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Summary)) {
                return false;
            }
            Summary other = (Summary) obj;
            return summary.getTodayListenedMs() == other.summary.getTodayListenedMs()
                    && summary.getLast7DaysListenedMs() == other.summary.getLast7DaysListenedMs()
                    && summary.getTotalListenedMs() == other.summary.getTotalListenedMs()
                    && summary.getListenedEpisodeCount() == other.summary.getListenedEpisodeCount();
        }

        @Override
        public int hashCode() {
            return (int) (summary.getTodayListenedMs() ^ summary.getLast7DaysListenedMs()
                    ^ summary.getTotalListenedMs() ^ summary.getListenedEpisodeCount());
        }
    }

    /** 分区标题。 */
    public static final class Section extends StatsListItem {

        private final String title;
        private final SectionAction action;

        public Section(String title, SectionAction action) {
            super(Type.SECTION);
            this.title = title == null ? "" : title;
            this.action = action == null ? SectionAction.NONE : action;
        }

        /** 标题文案。 */
        public String getTitle() {
            return title;
        }

        /** 标题右侧的操作。 */
        public SectionAction getAction() {
            return action;
        }

        @Override
        public String stableId() {
            return "section:" + title;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Section)) {
                return false;
            }
            Section other = (Section) obj;
            return title.equals(other.title) && action == other.action;
        }

        @Override
        public int hashCode() {
            return title.hashCode() * 31 + action.hashCode();
        }
    }

    /** 订阅收听排行条目。 */
    public static final class FeedStat extends StatsListItem {

        private final FeedListeningStat stat;

        public FeedStat(FeedListeningStat stat) {
            super(Type.FEED_STAT);
            this.stat = stat;
        }

        /** 统计数据。 */
        public FeedListeningStat getStat() {
            return stat;
        }

        @Override
        public String stableId() {
            return "feed:" + stat.getFeedId();
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof FeedStat)) {
                return false;
            }
            FeedStat other = (FeedStat) obj;
            return stat.getFeedId() == other.stat.getFeedId()
                    && stat.getListenedMs() == other.stat.getListenedMs()
                    && String.valueOf(stat.getFeedTitle()).equals(String.valueOf(other.stat.getFeedTitle()));
        }

        @Override
        public int hashCode() {
            return (int) (stat.getFeedId() * 31 + stat.getListenedMs());
        }
    }

    /** 未听剧集条目。 */
    public static final class Unplayed extends StatsListItem {

        private final UnplayedEpisode episode;

        public Unplayed(UnplayedEpisode episode) {
            super(Type.UNPLAYED);
            this.episode = episode;
        }

        /** 剧集信息。 */
        public UnplayedEpisode getEpisode() {
            return episode;
        }

        @Override
        public String stableId() {
            return "unplayed:" + episode.getEpisodeId();
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Unplayed)) {
                return false;
            }
            Unplayed other = (Unplayed) obj;
            return episode.getEpisodeId() == other.episode.getEpisodeId()
                    && episode.getPositionMs() == other.episode.getPositionMs();
        }

        @Override
        public int hashCode() {
            return (int) (episode.getEpisodeId() * 31 + episode.getPositionMs());
        }
    }

    /** 播放历史条目。 */
    public static final class History extends StatsListItem {

        private final PlaybackHistoryItem item;

        public History(PlaybackHistoryItem item) {
            super(Type.HISTORY);
            this.item = item;
        }

        /** 历史信息。 */
        public PlaybackHistoryItem getItem() {
            return item;
        }

        @Override
        public String stableId() {
            return "history:" + item.getEpisodeId();
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof History)) {
                return false;
            }
            History other = (History) obj;
            return item.getEpisodeId() == other.item.getEpisodeId()
                    && item.getSessionCount() == other.item.getSessionCount()
                    && item.getTotalListenedMs() == other.item.getTotalListenedMs()
                    && item.getLastListenedAt() == other.item.getLastListenedAt();
        }

        @Override
        public int hashCode() {
            return (int) (item.getEpisodeId() * 31 + item.getSessionCount());
        }
    }

    /** 空状态条目。 */
    public static final class Empty extends StatsListItem {

        private final String message;

        public Empty(String message) {
            super(Type.EMPTY);
            this.message = message == null ? "" : message;
        }

        /** 提示文案。 */
        public String getMessage() {
            return message;
        }

        @Override
        public String stableId() {
            return "empty:" + message;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Empty)) {
                return false;
            }
            return message.equals(((Empty) obj).message);
        }

        @Override
        public int hashCode() {
            return message.hashCode();
        }
    }
}
