package com.localpodcast.core.model;

import java.util.Objects;

/**
 * 播客发现页的推荐条目。
 *
 * <p>该模型只描述在线目录返回的候选结果，订阅前不会写入 {@code feeds} 表。
 */
public final class DiscoverItem {

    private final String id;
    private final String title;
    private final String author;
    private final String description;
    private final String imageUrl;
    private final String feedUrl;
    private final String category;
    private final int episodeCount;
    private final int rank;

    public DiscoverItem(String id, String title, String author, String description,
                        String imageUrl, String feedUrl, String category,
                        int episodeCount, int rank) {
        this.id = id == null ? "" : id;
        this.title = title == null ? "" : title;
        this.author = author == null ? "" : author;
        this.description = description == null ? "" : description;
        this.imageUrl = imageUrl == null ? "" : imageUrl;
        this.feedUrl = feedUrl == null ? "" : feedUrl;
        this.category = category == null ? "" : category;
        this.episodeCount = Math.max(0, episodeCount);
        this.rank = Math.max(0, rank);
    }

    /** 目录中的唯一标识（如 iTunes collectionId）。 */
    public String getId() {
        return id;
    }

    /** 节目名称。 */
    public String getTitle() {
        return title;
    }

    /** 作者 / 出品方。 */
    public String getAuthor() {
        return author;
    }

    /** 节目简介，目录未提供时为空字符串。 */
    public String getDescription() {
        return description;
    }

    /** 封面图地址。 */
    public String getImageUrl() {
        return imageUrl;
    }

    /** 订阅源地址，用于调用 {@code FeedRepository.subscribe()}。 */
    public String getFeedUrl() {
        return feedUrl;
    }

    /** 主分类名称。 */
    public String getCategory() {
        return category;
    }

    /** 目录给出的集数，未知时为 0。 */
    public int getEpisodeCount() {
        return episodeCount;
    }

    /** 热门榜排名（从 1 开始），普通搜索结果为 0。 */
    public int getRank() {
        return rank;
    }

    /** 是否具备可订阅的 RSS 地址。 */
    public boolean hasFeedUrl() {
        return !feedUrl.trim().isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DiscoverItem)) {
            return false;
        }
        DiscoverItem that = (DiscoverItem) other;
        return episodeCount == that.episodeCount
                && rank == that.rank
                && Objects.equals(id, that.id)
                && Objects.equals(title, that.title)
                && Objects.equals(author, that.author)
                && Objects.equals(description, that.description)
                && Objects.equals(imageUrl, that.imageUrl)
                && Objects.equals(feedUrl, that.feedUrl)
                && Objects.equals(category, that.category);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, author, description, imageUrl, feedUrl,
                category, episodeCount, rank);
    }
}
