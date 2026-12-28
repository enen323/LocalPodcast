package com.localpodcast.core.database.repository;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.text.UrlNormalizer;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.EpisodeDao;
import com.localpodcast.core.database.dao.FeedDao;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedCategoryEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.FetchResult;
import com.localpodcast.core.model.OpmlEntry;
import com.localpodcast.core.model.OpmlExportResult;
import com.localpodcast.core.model.OpmlImportResult;
import com.localpodcast.core.model.ParseResult;
import com.localpodcast.core.model.repository.OpmlRepository;
import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.parser.FeedParser;
import com.localpodcast.core.parser.opml.OpmlParseResult;
import com.localpodcast.core.parser.opml.OpmlParser;
import com.localpodcast.core.parser.opml.OpmlWriter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * OPML 导入导出实现。
 *
 * <p>导入先解析并抓取全部条目，再在单个事务内写入：非法 OPML 或写入失败都不会留下半成品。
 */
public final class OpmlRepositoryImpl implements OpmlRepository {

    private final AppDatabase database;
    private final FeedDao feedDao;
    private final EpisodeDao episodeDao;
    private final FeedHttpClient httpClient;
    private final FeedParser parser;
    private final OpmlParser opmlParser;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public OpmlRepositoryImpl(AppDatabase database, FeedHttpClient httpClient, FeedParser parser,
                               WriteQueue writeQueue, Clock clock) {
        this.database = database;
        this.feedDao = database.feedDao();
        this.episodeDao = database.episodeDao();
        this.httpClient = httpClient;
        this.parser = parser;
        this.opmlParser = new OpmlParser();
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    @Override
    public OpmlImportResult importOpml(String opmlXml) {
        OpmlParseResult parsed = opmlParser.parse(opmlXml);
        if (!parsed.isValid()) {
            return OpmlImportResult.error(parsed.getErrorMessage());
        }
        List<OpmlEntry> entries = parsed.getEntries();
        int duplicates = 0;
        int failed = 0;
        Set<String> seen = new HashSet<>();
        List<PendingFeed> pending = new ArrayList<>();
        for (OpmlEntry entry : entries) {
            String normalized = UrlNormalizer.normalize(entry.xmlUrl);
            if (normalized == null) {
                failed++;
                continue;
            }
            if (!seen.add(normalized) || feedDao.findByUrl(normalized) != null) {
                duplicates++;
                continue;
            }
            FetchResult fetch = httpClient.fetch(normalized, null, null);
            if (fetch.isError()) {
                failed++;
                continue;
            }
            ParseResult result = parser.parse(fetch.getBody(), normalized);
            if (!result.isSuccess()) {
                failed++;
                continue;
            }
            pending.add(new PendingFeed(result, fetch, entry.categories));
        }
        int imported = 0;
        if (!pending.isEmpty()) {
            long now = clock.nowMillis();
            Integer count = write(() -> database.runInTransaction(() -> {
                int inserted = 0;
                for (PendingFeed item : pending) {
                    persist(item, now);
                    inserted++;
                }
                return inserted;
            }));
            imported = count == null ? 0 : count;
        }
        return OpmlImportResult.success(imported, duplicates, failed, entries);
    }

    @Override
    public OpmlExportResult exportOpml() {
        List<FeedEntity> feeds = feedDao.getAll();
        List<OpmlEntry> entries = new ArrayList<>(feeds.size());
        for (FeedEntity feed : feeds) {
            OpmlEntry entry = new OpmlEntry();
            entry.title = feed.title == null ? feed.url : feed.title;
            entry.xmlUrl = feed.url;
            entry.htmlUrl = feed.siteUrl;
            entry.categories.addAll(feedDao.getCategories(feed.id));
            entries.add(entry);
        }
        return new OpmlExportResult(OpmlWriter.write(entries), entries.size());
    }

    private void persist(PendingFeed pending, long now) {
        ParseResult parsed = pending.result;
        FeedEntity entity = new FeedEntity();
        entity.url = parsed.getFeed().url;
        entity.title = parsed.getFeed().title;
        entity.siteUrl = parsed.getFeed().siteUrl;
        entity.description = parsed.getFeed().description;
        entity.imageUrl = parsed.getFeed().imageUrl;
        entity.author = parsed.getFeed().author;
        entity.etag = pending.fetch.getEtag();
        entity.lastModified = pending.fetch.getLastModified();
        entity.lastFetchedAt = now;
        entity.lastSuccessAt = now;
        entity.subscribedAt = now;
        entity.updatedAt = now;
        long feedId = feedDao.insert(entity);
        if (feedId <= 0) {
            feedId = feedDao.findByUrl(entity.url).id;
        }
        Set<String> names = new java.util.LinkedHashSet<>();
        for (String category : parsed.getFeed().categories) {
            if (category != null && !category.trim().isEmpty()) {
                names.add(category.trim());
            }
        }
        if (pending.opmlCategories != null) {
            for (String category : pending.opmlCategories) {
                if (category != null && !category.trim().isEmpty()) {
                    names.add(category.trim());
                }
            }
        }
        for (String name : names) {
            FeedCategoryEntity categoryEntity = new FeedCategoryEntity();
            categoryEntity.feedId = feedId;
            categoryEntity.category = name;
            categoryEntity.origin = com.localpodcast.core.model.CategoryTag.ORIGIN_FEED;
            feedDao.insertCategory(categoryEntity);
        }
        for (Episode episode : parsed.getEpisodes()) {
            EpisodeEntity episodeEntity = new EpisodeEntity();
            episodeEntity.feedId = feedId;
            episodeEntity.guid = episode.guid == null ? "" : episode.guid;
            episodeEntity.title = episode.title;
            episodeEntity.link = episode.link;
            episodeEntity.description = episode.description;
            episodeEntity.contentHtml = episode.contentHtml;
            episodeEntity.enclosureUrl = episode.enclosureUrl;
            episodeEntity.mimeType = episode.mimeType;
            episodeEntity.sizeBytes = episode.sizeBytes;
            episodeEntity.durationMs = episode.durationMs;
            episodeEntity.publishedAt = episode.publishedAt;
            episodeEntity.imageUrl = episode.imageUrl;
            episodeEntity.chaptersUrl = episode.chaptersUrl;
            episodeEntity.transcriptUrl = episode.transcriptUrl;
            episodeEntity.transcriptType = episode.transcriptType;
            episodeEntity.mediaKind = episode.mediaKind;
            episodeEntity.alternateUrl = episode.alternateUrl;
            episodeEntity.alternateMimeType = episode.alternateMimeType;
            episodeEntity.inFeed = true;
            episodeEntity.addedAt = now;
            episodeEntity.updatedAt = now;
            episodeDao.insert(episodeEntity);
        }
        FeedSourceRepositoryImpl.seedPrimarySource(database, feedId, now);
    }

    private <T> T write(java.util.concurrent.Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("写操作失败", e);
        }
    }

    /** 待写入的订阅（解析结果 + 网络响应）。 */
    private static final class PendingFeed {

        private final ParseResult result;
        private final FetchResult fetch;
        private final List<String> opmlCategories;

        PendingFeed(ParseResult result, FetchResult fetch, List<String> opmlCategories) {
            this.result = result;
            this.fetch = fetch;
            this.opmlCategories = opmlCategories;
        }
    }
}
