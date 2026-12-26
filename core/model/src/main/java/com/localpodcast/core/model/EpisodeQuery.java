package com.localpodcast.core.model;

import java.util.Objects;

/**
 * 剧集列表查询条件（不可变）。
 *
 * <p>条件之间取交集：订阅范围（{@code feedId}）、分类、关键词与筛选口径同时生效。
 */
public final class EpisodeQuery {

    /** 每页剧集数量。 */
    public static final int PAGE_SIZE = 20;

    private final long feedId;
    private final String category;
    private final String keyword;
    private final EpisodeFilter filter;
    private final int limit;
    private final int offset;

    private EpisodeQuery(Builder builder) {
        this.feedId = builder.feedId;
        this.category = builder.category;
        this.keyword = builder.keyword;
        this.filter = builder.filter == null ? EpisodeFilter.ALL : builder.filter;
        this.limit = builder.limit <= 0 ? PAGE_SIZE : builder.limit;
        this.offset = builder.offset < 0 ? 0 : builder.offset;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** 订阅 id，0 表示全部订阅。 */
    public long getFeedId() {
        return feedId;
    }

    /** 分类名，null 表示全部分类；“未分类”表示没有分类的订阅。 */
    public String getCategory() {
        return category;
    }

    /** 关键词，null 表示不过滤。 */
    public String getKeyword() {
        return keyword;
    }

    /** 筛选口径。 */
    public EpisodeFilter getFilter() {
        return filter;
    }

    /** 单页数量。 */
    public int getLimit() {
        return limit;
    }

    /** 本页起始偏移。 */
    public int getOffset() {
        return offset;
    }

    /** 是否为第一页。 */
    public boolean isFirstPage() {
        return offset == 0;
    }

    /** 返回同一条件、不同分页位置的查询。 */
    public EpisodeQuery withPage(int newOffset, int newLimit) {
        return toBuilder().offset(newOffset).limit(newLimit).build();
    }

    /** 返回同一条件、其它筛选口径的查询。 */
    public EpisodeQuery withFilter(EpisodeFilter newFilter) {
        return toBuilder().filter(newFilter).build();
    }

    /** 返回同一条件、其它关键词的查询。 */
    public EpisodeQuery withKeyword(String newKeyword) {
        return toBuilder().keyword(newKeyword).build();
    }

    /** 返回同一条件、其它分类的查询。 */
    public EpisodeQuery withCategory(String newCategory) {
        return toBuilder().category(newCategory).build();
    }

    /** 返回同一条件、其它订阅范围的查询。 */
    public EpisodeQuery withFeedId(long newFeedId) {
        return toBuilder().feedId(newFeedId).build();
    }

    public Builder toBuilder() {
        Builder builder = new Builder();
        builder.feedId = feedId;
        builder.category = category;
        builder.keyword = keyword;
        builder.filter = filter;
        builder.limit = limit;
        builder.offset = offset;
        return builder;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof EpisodeQuery)) {
            return false;
        }
        EpisodeQuery that = (EpisodeQuery) other;
        return feedId == that.feedId
                && limit == that.limit
                && offset == that.offset
                && Objects.equals(category, that.category)
                && Objects.equals(keyword, that.keyword)
                && filter == that.filter;
    }

    @Override
    public int hashCode() {
        return Objects.hash(feedId, category, keyword, filter, limit, offset);
    }

    @Override
    public String toString() {
        return "EpisodeQuery{feedId=" + feedId + ", category=" + category + ", keyword=" + keyword
                + ", filter=" + filter + ", limit=" + limit + ", offset=" + offset + '}';
    }

    /** 查询条件构造器。 */
    public static final class Builder {

        private long feedId;
        private String category;
        private String keyword;
        private EpisodeFilter filter = EpisodeFilter.ALL;
        private int limit = PAGE_SIZE;
        private int offset;

        /** 限定单个订阅，0 表示全部订阅。 */
        public Builder feedId(long value) {
            this.feedId = value;
            return this;
        }

        /** 限定分类，null 表示全部。 */
        public Builder category(String value) {
            this.category = value;
            return this;
        }

        /** 限定关键词，null 或空白表示不过滤。 */
        public Builder keyword(String value) {
            String trimmed = value == null ? null : value.trim();
            this.keyword = trimmed == null || trimmed.isEmpty() ? null : trimmed;
            return this;
        }

        /** 限定筛选口径。 */
        public Builder filter(EpisodeFilter value) {
            this.filter = value;
            return this;
        }

        /** 单页数量。 */
        public Builder limit(int value) {
            this.limit = value;
            return this;
        }

        /** 本页起始偏移。 */
        public Builder offset(int value) {
            this.offset = value;
            return this;
        }

        public EpisodeQuery build() {
            return new EpisodeQuery(this);
        }
    }
}
