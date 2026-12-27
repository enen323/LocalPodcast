package com.localpodcast.feature.episodes;

import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.knowledge.KnowledgeCard;

/**
 * 剧集详情界面状态（不可变）。
 */
public final class EpisodeDetailUiState {

    private final long episodeId;
    private final String title;
    private final String feedTitle;
    private final Long publishedAt;
    private final Long durationMs;
    private final Long sizeBytes;
    private final boolean favorite;
    private final boolean video;
    private final boolean playable;
    private final int progressPercent;
    private final DownloadState downloadState;
    private final boolean downloaded;
    private final boolean hasChapters;
    private final boolean hasTranscript;
    private final KnowledgeCard knowledgeCard;
    private final boolean loading;
    private final boolean missing;

    public EpisodeDetailUiState(long episodeId, String title, String feedTitle, Long publishedAt,
                                Long durationMs, Long sizeBytes, boolean favorite, boolean video,
                                boolean playable, int progressPercent, DownloadState downloadState,
                                boolean downloaded, boolean hasChapters, boolean hasTranscript,
                                KnowledgeCard knowledgeCard, boolean loading, boolean missing) {
        this.episodeId = episodeId;
        this.title = title;
        this.feedTitle = feedTitle;
        this.publishedAt = publishedAt;
        this.durationMs = durationMs;
        this.sizeBytes = sizeBytes;
        this.favorite = favorite;
        this.video = video;
        this.playable = playable;
        this.progressPercent = progressPercent;
        this.downloadState = downloadState;
        this.downloaded = downloaded;
        this.hasChapters = hasChapters;
        this.hasTranscript = hasTranscript;
        this.knowledgeCard = knowledgeCard;
        this.loading = loading;
        this.missing = missing;
    }

    /** 剧集 id。 */
    public long getEpisodeId() {
        return episodeId;
    }

    /** 标题。 */
    public String getTitle() {
        return title;
    }

    /** 所属订阅标题。 */
    public String getFeedTitle() {
        return feedTitle;
    }

    /** 发布时间（毫秒）。 */
    public Long getPublishedAt() {
        return publishedAt;
    }

    /** 时长（毫秒）。 */
    public Long getDurationMs() {
        return durationMs;
    }

    /** 文件大小（字节）。 */
    public Long getSizeBytes() {
        return sizeBytes;
    }

    /** 是否收藏。 */
    public boolean isFavorite() {
        return favorite;
    }

    /** 是否视频剧集。 */
    public boolean isVideo() {
        return video;
    }

    /** 是否可播放。 */
    public boolean isPlayable() {
        return playable;
    }

    /** 播放进度百分比。 */
    public int getProgressPercent() {
        return progressPercent;
    }

    /** 下载状态。 */
    public DownloadState getDownloadState() {
        return downloadState;
    }

    /** 是否已下载。 */
    public boolean isDownloaded() {
        return downloaded;
    }

    /** 是否有章节。 */
    public boolean hasChapters() {
        return hasChapters;
    }

    /** 是否有字幕。 */
    public boolean hasTranscript() {
        return hasTranscript;
    }

    /** 本期知识卡片。 */
    public KnowledgeCard getKnowledgeCard() {
        return knowledgeCard;
    }

    /** 是否正在加载。 */
    public boolean isLoading() {
        return loading;
    }

    /** 剧集是否存在。 */
    public boolean isMissing() {
        return missing;
    }
}
