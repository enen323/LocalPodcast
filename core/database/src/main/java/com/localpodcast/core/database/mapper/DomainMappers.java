package com.localpodcast.core.database.mapper;

import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.PlaybackProgress;

import java.util.Collections;
import java.util.List;

/**
 * 领域模型与数据库实体的转换。
 */
public final class DomainMappers {

    private DomainMappers() {
    }

    /** 订阅实体转领域模型。 */
    public static Feed toDomain(FeedEntity entity, List<String> categories) {
        Feed feed = new Feed();
        feed.id = entity.id;
        feed.url = entity.url;
        feed.title = entity.title;
        feed.siteUrl = entity.siteUrl;
        feed.description = entity.description;
        feed.imageUrl = entity.imageUrl;
        feed.author = entity.author;
        feed.etag = entity.etag;
        feed.lastModified = entity.lastModified;
        feed.lastFetchedAt = entity.lastFetchedAt;
        feed.lastSuccessAt = entity.lastSuccessAt;
        feed.lastError = entity.lastError;
        feed.sortOrder = entity.sortOrder;
        feed.keepUpdated = entity.keepUpdated;
        feed.autoDownloadEnabled = entity.autoDownloadEnabled;
        feed.autoDownloadLimit = entity.autoDownloadLimit;
        feed.autoDownloadEnabledAt = entity.autoDownloadEnabledAt;
        feed.autoDeleteAfterDays = entity.autoDeleteAfterDays;
        feed.playbackSpeedOverride = entity.playbackSpeedOverride;
        feed.skipIntroMs = entity.skipIntroMs;
        feed.skipOutroMs = entity.skipOutroMs;
        feed.skipSilenceOverride = entity.skipSilenceOverride;
        feed.volumeBoostOverride = entity.volumeBoostOverride;
        feed.subscribedAt = entity.subscribedAt;
        feed.updatedAt = entity.updatedAt;
        feed.notifyEnabled = entity.notifyEnabled;
        feed.consecutiveFailures = entity.consecutiveFailures;
        feed.lastErrorType = entity.lastErrorType;
        feed.lastHealthCheckAt = entity.lastHealthCheckAt;
        if (categories != null) {
            feed.categories.addAll(categories);
        }
        return feed;
    }

    /** 剧集实体转领域模型。 */
    public static Episode toDomain(EpisodeEntity entity) {
        Episode episode = new Episode();
        episode.id = entity.id;
        episode.feedId = entity.feedId;
        episode.guid = entity.guid;
        episode.title = entity.title;
        episode.link = entity.link;
        episode.description = entity.description;
        episode.contentHtml = entity.contentHtml;
        episode.enclosureUrl = entity.enclosureUrl;
        episode.mimeType = entity.mimeType;
        episode.sizeBytes = entity.sizeBytes;
        episode.durationMs = entity.durationMs;
        episode.publishedAt = entity.publishedAt;
        episode.imageUrl = entity.imageUrl;
        episode.chaptersUrl = entity.chaptersUrl;
        episode.transcriptUrl = entity.transcriptUrl;
        episode.transcriptType = entity.transcriptType;
        episode.mediaKind = entity.mediaKind;
        episode.alternateUrl = entity.alternateUrl;
        episode.alternateMimeType = entity.alternateMimeType;
        episode.favorite = entity.favorite;
        episode.inFeed = entity.inFeed;
        episode.addedAt = entity.addedAt;
        episode.updatedAt = entity.updatedAt;
        return episode;
    }

    /** 播放进度实体转领域模型。 */
    public static PlaybackProgress toDomain(PlaybackProgressEntity entity) {
        PlaybackProgress progress = new PlaybackProgress();
        progress.episodeId = entity.episodeId;
        progress.positionMs = entity.positionMs;
        progress.durationMs = entity.durationMs;
        progress.completed = entity.completed;
        progress.lastPlayedAt = entity.lastPlayedAt;
        progress.updatedAt = entity.updatedAt;
        return progress;
    }

    /** 领域剧集转实体（用于 upsert）。 */
    public static EpisodeEntity toEntity(Episode episode, long feedId, long timestamp) {
        EpisodeEntity entity = new EpisodeEntity();
        entity.feedId = feedId;
        entity.guid = episode.guid == null ? "" : episode.guid;
        entity.title = episode.title;
        entity.link = episode.link;
        entity.description = episode.description;
        entity.contentHtml = episode.contentHtml;
        entity.enclosureUrl = episode.enclosureUrl;
        entity.mimeType = episode.mimeType;
        entity.sizeBytes = episode.sizeBytes;
        entity.durationMs = episode.durationMs;
        entity.publishedAt = episode.publishedAt;
        entity.imageUrl = episode.imageUrl;
        entity.chaptersUrl = episode.chaptersUrl;
        entity.transcriptUrl = episode.transcriptUrl;
        entity.transcriptType = episode.transcriptType;
        entity.mediaKind = episode.mediaKind == null ? com.localpodcast.core.model.MediaKind.AUDIO : episode.mediaKind;
        entity.alternateUrl = episode.alternateUrl;
        entity.alternateMimeType = episode.alternateMimeType;
        entity.favorite = episode.favorite;
        entity.inFeed = true;
        entity.addedAt = timestamp;
        entity.updatedAt = timestamp;
        return entity;
    }

    /** 空列表兜底。 */
    public static <T> List<T> emptyIfNull(List<T> list) {
        return list == null ? Collections.emptyList() : list;
    }
}
