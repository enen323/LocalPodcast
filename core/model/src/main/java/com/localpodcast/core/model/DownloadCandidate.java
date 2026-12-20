package com.localpodcast.core.model;

/**
 * 自动下载候选剧集：只包含筛选所需的最小信息。
 */
public final class DownloadCandidate {

    private final long episodeId;
    private final long feedId;
    private final String title;
    private final Long publishedAt;
    private final Long addedAt;
    private final MediaKind mediaKind;
    private final Long sizeBytes;

    public DownloadCandidate(long episodeId, long feedId, String title, Long publishedAt, Long addedAt,
                             MediaKind mediaKind, Long sizeBytes) {
        this.episodeId = episodeId;
        this.feedId = feedId;
        this.title = title;
        this.publishedAt = publishedAt;
        this.addedAt = addedAt;
        this.mediaKind = mediaKind;
        this.sizeBytes = sizeBytes;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public long getFeedId() {
        return feedId;
    }

    public String getTitle() {
        return title;
    }

    public Long getPublishedAt() {
        return publishedAt;
    }

    /** 首次入库时间戳，用于"仅下载开启之后新增的剧集"判定。 */
    public Long getAddedAt() {
        return addedAt;
    }

    public MediaKind getMediaKind() {
        return mediaKind;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    /** 是否为视频（视频本期不下载）。 */
    public boolean isVideo() {
        return mediaKind == MediaKind.VIDEO;
    }
}
