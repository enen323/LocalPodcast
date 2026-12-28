package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.SingleFlight;
import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.text.UrlNormalizer;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.AppMetaDao;
import com.localpodcast.core.database.dao.CustomCategoryDao;
import com.localpodcast.core.database.dao.EpisodeDao;
import com.localpodcast.core.database.dao.FeedDao;
import com.localpodcast.core.database.dao.InboxDao;
import com.localpodcast.core.database.entity.AppMetaEntity;
import com.localpodcast.core.database.entity.CategoryCount;
import com.localpodcast.core.database.entity.CustomCategoryEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedCategoryEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.FeedLatestEpisode;
import com.localpodcast.core.database.entity.FeedSourceEntity;
import com.localpodcast.core.database.entity.FeedUnreadCount;
import com.localpodcast.core.database.mapper.DomainMappers;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.CategoryTag;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedHealth;
import com.localpodcast.core.model.FeedRefreshListener;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.FetchResult;
import com.localpodcast.core.model.ParseResult;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.parser.FeedParser;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 订阅仓库实现。
 *
 * <p>读走 Room LiveData（单一数据源），写全部进入单线程写队列串行执行；
 * 刷新写入、添加订阅与取消订阅都在 Room 事务内完成，避免出现半写入状态。
 *
 * <p>写方法会阻塞调用线程直到写入完成，调用方需在后台线程调用。
 */
public final class SubscriptionRepository implements FeedRepository {

    private final AppDatabase database;
    private final FeedDao feedDao;
    private final EpisodeDao episodeDao;
    private final InboxDao inboxDao;
    private final AppMetaDao appMetaDao;
    private final CustomCategoryDao customCategoryDao;
    private final FeedHttpClient httpClient;
    private final FeedParser parser;
    private final WriteQueue writeQueue;
    private final Clock clock;

    /** 同一订阅的并发刷新只执行一次（单飞）。 */
    private final SingleFlight<Long, RefreshResult> refreshFlights = new SingleFlight<>();

    /** 刷新完成回调（自动下载在刷新后触发评估）。 */
    private final java.util.concurrent.CopyOnWriteArrayList<FeedRefreshListener> refreshListeners =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private final FeedListLiveData feeds;
    private final MediatorLiveData<List<Category>> categories = new MediatorLiveData<>();
    private final MediatorLiveData<List<FeedSummary>> feedSummaries = new MediatorLiveData<>();
    private List<Feed> latestFeeds = Collections.emptyList();
    private Map<Long, Integer> latestUnreadCounts = Collections.emptyMap();
    private Map<Long, Long> latestEpisodeTimes = Collections.emptyMap();
    private List<CategoryCount> latestCategoryCounts = Collections.emptyList();
    private int latestUncategorizedCount;

    public SubscriptionRepository(AppDatabase database, FeedHttpClient httpClient, FeedParser parser,
                                  WriteQueue writeQueue, Clock clock) {
        this.database = database;
        this.feedDao = database.feedDao();
        this.episodeDao = database.episodeDao();
        this.inboxDao = database.inboxDao();
        this.appMetaDao = database.appMetaDao();
        this.customCategoryDao = database.customCategoryDao();
        this.httpClient = httpClient;
        this.parser = parser;
        this.writeQueue = writeQueue;
        this.clock = clock;
        this.feeds = new FeedListLiveData(feedDao.observeAll());
        categories.addSource(feedDao.observeCategoryCounts(), counts -> {
            latestCategoryCounts = counts == null ? Collections.emptyList() : counts;
            rebuildCategories();
        });
        categories.addSource(feedDao.observeUncategorizedCount(), count -> {
            latestUncategorizedCount = count == null ? 0 : count;
            rebuildCategories();
        });
        feedSummaries.addSource(feeds, list -> {
            latestFeeds = list == null ? Collections.emptyList() : list;
            rebuildFeedSummaries();
        });
        feedSummaries.addSource(episodeDao.observeUnreadCounts(), counts -> {
            Map<Long, Integer> unread = new HashMap<>();
            if (counts != null) {
                for (FeedUnreadCount count : counts) {
                    unread.put(count.feedId, count.unreadCount);
                }
            }
            latestUnreadCounts = unread;
            rebuildFeedSummaries();
        });
        feedSummaries.addSource(episodeDao.observeLatestPublishedAt(), latest -> {
            Map<Long, Long> times = new HashMap<>();
            if (latest != null) {
                for (FeedLatestEpisode item : latest) {
                    if (item.latestPublishedAt != null) {
                        times.put(item.feedId, item.latestPublishedAt);
                    }
                }
            }
            latestEpisodeTimes = times;
            rebuildFeedSummaries();
        });
    }

    // ------------------------------------------------------------------ 读

    @Override
    public LiveData<List<Feed>> observeFeeds() {
        return feeds;
    }

    @Override
    public LiveData<List<Feed>> observeFeedsByCategory(String category) {
        LiveData<List<FeedEntity>> source = Category.UNCLASSIFIED.equals(category)
                ? feedDao.observeUncategorized()
                : feedDao.observeByCategory(category);
        return new FeedListLiveData(source);
    }

    @Override
    public LiveData<List<Category>> observeCategories() {
        return categories;
    }

    @Override
    public LiveData<List<FeedSummary>> observeFeedSummaries() {
        return feedSummaries;
    }

    @Override
    public List<Long> getEpisodeIds(long feedId) {
        return episodeDao.getIdsByFeed(feedId);
    }

    @Override
    public Feed findFeedById(long feedId) {
        FeedEntity entity = feedDao.findById(feedId);
        return entity == null ? null
                : DomainMappers.toDomain(entity, feedDao.getCategories(feedId));
    }

    @Override
    public Feed findFeedByUrl(String url) {
        String normalized = UrlNormalizer.normalize(url);
        if (normalized == null) {
            return null;
        }
        FeedEntity entity = feedDao.findByUrl(normalized);
        return entity == null ? null
                : DomainMappers.toDomain(entity, feedDao.getCategories(entity.id));
    }

    // ------------------------------------------------------------------ 写

    @Override
    public SubscriptionResult subscribe(String rawUrl) {
        String normalized = UrlNormalizer.normalize(rawUrl);
        if (normalized == null) {
            return SubscriptionResult.invalidUrl("订阅地址无效，请使用 http/https 链接");
        }
        FeedEntity existing = feedDao.findByUrl(normalized);
        if (existing != null) {
            return SubscriptionResult.duplicate(existing.id);
        }
        long now = clock.nowMillis();
        FetchResult fetch = httpClient.fetch(normalized, null, null);
        if (fetch.isError()) {
            String category = FeedHealth.categorize(fetch.getErrorType(), fetch.getHttpCode()).name();
            write(() -> insertFailedFeed(normalized, fetch.getErrorMessage(), category, now));
            return SubscriptionResult.failed(fetch.getErrorMessage());
        }
        ParseResult parsed = parser.parse(fetch.getBody(), normalized);
        if (!parsed.isSuccess()) {
            write(() -> insertFailedFeed(normalized, parsed.getErrorMessage(),
                    FeedHealth.parseError().name(), now));
            return SubscriptionResult.failed(parsed.getErrorMessage());
        }
        long feedId = write(() -> persistFeed(parsed, fetch, now));
        return SubscriptionResult.subscribed(feedId);
    }

    @Override
    public boolean unsubscribe(long feedId) {
        // 先取出已下载文件路径：删除订阅会级联清掉下载记录，文件需要单独清理
        List<String> downloadedPaths = episodeDao.getDownloadPathsByFeed(feedId);
        Integer deleted = write(() -> feedDao.deleteById(feedId));
        boolean removed = deleted != null && deleted > 0;
        if (removed) {
            for (String path : downloadedPaths) {
                deleteQuietly(path);
                deleteQuietly(path + ".part");
            }
        }
        return removed;
    }

    @Override
    public void setKeepUpdated(long feedId, boolean keepUpdated) {
        long now = clock.nowMillis();
        write(() -> feedDao.updateKeepUpdated(feedId, keepUpdated, now));
    }

    @Override
    public void updatePlaybackPreferences(long feedId, PlaybackPreferences preferences) {
        PlaybackPreferences target = preferences == null
                ? PlaybackPreferences.followGlobal() : preferences;
        long now = clock.nowMillis();
        write(() -> feedDao.updatePlaybackPreferences(feedId,
                target.getPlaybackSpeedOverride(),
                target.getSkipIntroMs(),
                target.getSkipOutroMs(),
                target.getSkipSilenceOverride(),
                target.getVolumeBoostDbOverride(),
                now));
    }

    @Override
    public PlaybackPreferences findPlaybackPreferences(long feedId) {
        FeedEntity entity = feedDao.findById(feedId);
        if (entity == null) {
            return null;
        }
        return new PlaybackPreferences(entity.playbackSpeedOverride, entity.skipIntroMs,
                entity.skipOutroMs, entity.skipSilenceOverride, entity.volumeBoostOverride);
    }

    @Override
    public void updateAutoDownload(long feedId, boolean enabled, int limit) {
        long now = clock.nowMillis();
        Long enabledAt = enabled ? now : null;
        write(() -> feedDao.updateAutoDownload(feedId, enabled, limit, enabledAt, now));
    }

    @Override
    public void updateAutoDownloadLimit(long feedId, int limit) {
        long now = clock.nowMillis();
        write(() -> feedDao.updateAutoDownloadLimit(feedId, limit, now));
    }

    @Override
    public void addRefreshListener(FeedRefreshListener listener) {
        if (listener != null) {
            refreshListeners.add(listener);
        }
    }

    @Override
    public RefreshResult refreshFeed(long feedId) {
        try {
            return refreshFlights.run(feedId, () -> doRefreshFeed(feedId));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("刷新失败", e);
        }
    }

    /** 单个订阅的刷新逻辑：按优先级依次尝试各源，主源失效时自动切换到可用备源。 */
    private RefreshResult doRefreshFeed(long feedId) {
        FeedEntity feed = feedDao.findById(feedId);
        if (feed == null) {
            return RefreshResult.failed("订阅不存在", 0);
        }
        long now = clock.nowMillis();
        List<FeedSourceEntity> sources = database.feedSourceDao().getByFeed(feedId);
        if (sources.isEmpty()) {
            FeedSourceRepositoryImpl.seedPrimarySource(database, feedId, now);
            sources = database.feedSourceDao().getByFeed(feedId);
        }
        String lastError = "订阅源刷新失败";
        String lastCategory = FeedHealth.ErrorCategory.UNKNOWN.name();
        int lastHttpCode = 0;
        for (FeedSourceEntity source : sources) {
            boolean switched = !feed.url.equals(source.url);
            FetchResult fetch = httpClient.fetch(source.url, source.etag, source.lastModified);
            if (fetch.isNotModified()) {
                write(() -> database.runInTransaction(() -> {
                    feedDao.markSuccess(feedId, now);
                    if (switched) {
                        database.feedSourceDao().updateState(source.id,
                                FeedSourceEntity.STATUS_ACTIVE, null, now,
                                source.etag, source.lastModified);
                        FeedSourceRepositoryImpl.promoteSource(database, feedId, source.id, now);
                    } else {
                        database.feedSourceDao().updateState(source.id,
                                FeedSourceEntity.STATUS_ACTIVE, null, now,
                                source.etag, source.lastModified);
                    }
                    return null;
                }));
                return switched
                        ? RefreshResult.updated(200, 0, 0, 0, 0, source.url)
                        : RefreshResult.notModified(fetch.getHttpCode());
            }
            if (fetch.isError()) {
                lastError = fetch.getErrorMessage();
                lastHttpCode = fetch.getHttpCode();
                lastCategory = FeedHealth.categorize(fetch.getErrorType(), fetch.getHttpCode()).name();
                String error = lastError;
                String category = lastCategory;
                write(() -> recordSourceFailure(source, error, category, now));
                continue;
            }
            ParseResult parsed = parser.parse(fetch.getBody(), source.url);
            if (!parsed.isSuccess()) {
                lastError = parsed.getErrorMessage();
                lastHttpCode = fetch.getHttpCode();
                lastCategory = FeedHealth.parseError().name();
                String error = lastError;
                String category = lastCategory;
                write(() -> recordSourceFailure(source, error, category, now));
                continue;
            }
            final FeedSourceEntity activeSource = source;
            RefreshCounts counts = write(() -> database.runInTransaction(() -> {
                database.feedSourceDao().updateState(activeSource.id,
                        FeedSourceEntity.STATUS_ACTIVE, null, now,
                        fetch.getEtag(), fetch.getLastModified());
                if (switched) {
                    FeedSourceRepositoryImpl.promoteSource(database, feedId, activeSource.id, now);
                }
                feedDao.updateMetadata(feedId, parsed.getFeed().title, parsed.getFeed().siteUrl,
                        parsed.getFeed().description, parsed.getFeed().imageUrl, parsed.getFeed().author,
                        fetch.getEtag(), fetch.getLastModified(), now);
                replaceCategories(feedId, parsed.getFeed().categories);
                UpsertOutcome outcome = upsertEpisodes(feedId, parsed.getEpisodes(), now, switched);
                insertInboxEntries(outcome.addedIds, now);
                int missing = markMissing(feedId, outcome.effectiveGuids, now);
                return new RefreshCounts(outcome.addedIds.size(),
                        parsed.getEpisodes().size() - outcome.addedIds.size(), missing);
            }));
            notifyRefreshed(feedId);
            return RefreshResult.updated(fetch.getHttpCode(), counts.added, counts.updated, counts.missing,
                    parsed.getSkippedItems().size(), switched ? source.url : null);
        }
        String error = lastError;
        String category = lastCategory;
        write(() -> feedDao.markFailureWithHealth(feedId, error, category, now));
        return RefreshResult.failed(error, lastHttpCode);
    }

    private void recordSourceFailure(FeedSourceEntity source, String error, String category, long now) {
        String status = FeedHealth.ErrorCategory.INVALID.name().equals(category)
                ? FeedSourceEntity.STATUS_BROKEN : source.status;
        database.feedSourceDao().updateState(source.id, status,
                error + "（" + category + "）", source.lastSuccessAt, source.etag, source.lastModified);
    }

    @Override
    public RefreshResult refreshAll() {
        List<FeedEntity> targets = feedDao.getKeepUpdated();
        int added = 0;
        int updated = 0;
        int missing = 0;
        int skipped = 0;
        int notModified = 0;
        int failed = 0;
        String switchedSourceUrl = null;
        for (FeedEntity feed : targets) {
            RefreshResult result = refreshFeed(feed.id);
            switch (result.getStatus()) {
                case UPDATED:
                    if (switchedSourceUrl == null && result.getSwitchedSourceUrl() != null) {
                        switchedSourceUrl = result.getSwitchedSourceUrl();
                    }
                    added += result.getNewEpisodeCount();
                    updated += result.getUpdatedEpisodeCount();
                    missing += result.getMissingEpisodeCount();
                    skipped += result.getSkippedItemCount();
                    break;
                case NOT_MODIFIED:
                    notModified++;
                    break;
                default:
                    failed++;
                    break;
            }
        }
        if (failed > 0 && added == 0 && updated == 0 && notModified == 0) {
            return RefreshResult.failed("全部订阅刷新失败", 0);
        }
        if (added == 0 && updated == 0 && failed == 0) {
            return RefreshResult.notModified(304);
        }
        return RefreshResult.updated(200, added, updated, missing, skipped, switchedSourceUrl);
    }

    // -------------------------------------------------------------- 内部实现

    /**
     * 通知刷新完成回调。
     *
     * <p>回调在写队列之外触发，避免回调方再次写库时与当前写事务互相等待。
     */
    private void notifyRefreshed(long feedId) {
        for (FeedRefreshListener listener : refreshListeners) {
            try {
                listener.onFeedRefreshed(feedId);
            } catch (RuntimeException ignored) {
                // 单个回调失败不影响刷新结果
            }
        }
    }

    private long insertFailedFeed(String url, String error, String errorType, long now) {
        FeedEntity entity = new FeedEntity();
        entity.url = url;
        entity.title = url;
        entity.lastError = error;
        entity.lastErrorType = errorType;
        entity.consecutiveFailures = 1;
        entity.lastHealthCheckAt = now;
        entity.lastFetchedAt = now;
        entity.subscribedAt = now;
        entity.updatedAt = now;
        long feedId = feedDao.insert(entity);
        return feedId > 0 ? feedId : feedDao.findByUrl(url).id;
    }

    private long persistFeed(ParseResult parsed, FetchResult fetch, long now) {
        FeedEntity entity = new FeedEntity();
        entity.url = parsed.getFeed().url;
        entity.title = parsed.getFeed().title;
        entity.siteUrl = parsed.getFeed().siteUrl;
        entity.description = parsed.getFeed().description;
        entity.imageUrl = parsed.getFeed().imageUrl;
        entity.author = parsed.getFeed().author;
        entity.etag = fetch.getEtag();
        entity.lastModified = fetch.getLastModified();
        entity.lastFetchedAt = now;
        entity.lastSuccessAt = now;
        entity.subscribedAt = now;
        entity.updatedAt = now;
        long feedId = feedDao.insert(entity);
        if (feedId <= 0) {
            feedId = feedDao.findByUrl(entity.url).id;
        }
        replaceCategories(feedId, parsed.getFeed().categories);
        List<Long> addedIds = upsertEpisodes(feedId, parsed.getEpisodes(), now).addedIds;
        insertInboxEntries(addedIds, now);
        FeedSourceRepositoryImpl.seedPrimarySource(database, feedId, now);
        return feedId;
    }

    @Override
    public void setUserCategories(long feedId, List<String> categories) {
        long now = clock.nowMillis();
        write(() -> database.runInTransaction(() -> {
            feedDao.deleteUserCategoriesByNameAll(feedId);
            if (categories == null) {
                return null;
            }
            for (String category : categories) {
                if (category == null || category.trim().isEmpty()) {
                    continue;
                }
                String name = category.trim();
                feedDao.upsertUserCategory(feedId, name);
                ensureCustomCategory(name, now);
            }
            return null;
        }));
    }

    @Override
    public List<CategoryTag> getCategoryTags(long feedId) {
        List<FeedCategoryEntity> rows = feedDao.getCategoriesWithOrigin(feedId);
        List<CategoryTag> tags = new ArrayList<>(rows.size());
        for (FeedCategoryEntity row : rows) {
            tags.add(new CategoryTag(row.category, row.origin));
        }
        return tags;
    }

    @Override
    public LiveData<List<String>> observeCustomCategories() {
        return Transformations.map(customCategoryDao.observeAll(), entities -> {
            List<String> names = new ArrayList<>();
            if (entities != null) {
                for (CustomCategoryEntity entity : entities) {
                    names.add(entity.name);
                }
            }
            return names;
        });
    }

    @Override
    public void createCustomCategory(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty() || customCategoryDao.find(normalized) != null) {
            return;
        }
        long now = clock.nowMillis();
        write(() -> ensureCustomCategory(normalized, now));
    }

    @Override
    public void renameCustomCategory(String oldName, String newName) {
        String oldNormalized = oldName == null ? "" : oldName.trim();
        String newNormalized = newName == null ? "" : newName.trim();
        if (oldNormalized.isEmpty() || newNormalized.isEmpty()
                || oldNormalized.equals(newNormalized)
                || customCategoryDao.find(oldNormalized) == null) {
            return;
        }
        write(() -> database.runInTransaction(() -> {
            boolean targetExists = customCategoryDao.find(newNormalized) != null;
            feedDao.mergeUserCategoryOnRename(oldNormalized, newNormalized);
            feedDao.deleteUserCategoriesByName(oldNormalized);
            if (targetExists) {
                customCategoryDao.delete(oldNormalized);
            } else {
                customCategoryDao.rename(oldNormalized, newNormalized);
            }
            return null;
        }));
    }

    @Override
    public void deleteCustomCategory(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty()) {
            return;
        }
        write(() -> database.runInTransaction(() -> {
            customCategoryDao.delete(normalized);
            feedDao.deleteUserCategoriesByName(normalized);
            return null;
        }));
    }

    @Override
    public void setNotifyEnabled(long feedId, boolean enabled) {
        long now = clock.nowMillis();
        write(() -> feedDao.updateNotifyEnabled(feedId, enabled, now));
    }

    @Override
    public void moveCustomCategory(String name, int direction) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty() || (direction != -1 && direction != 1)) {
            return;
        }
        write(() -> database.runInTransaction(() -> {
            List<CustomCategoryEntity> all = customCategoryDao.getAll();
            int index = -1;
            for (int i = 0; i < all.size(); i++) {
                if (normalized.equals(all.get(i).name)) {
                    index = i;
                    break;
                }
            }
            int target = index + direction;
            if (index < 0 || target < 0 || target >= all.size()) {
                return null;
            }
            CustomCategoryEntity first = all.get(index);
            CustomCategoryEntity second = all.get(target);
            int order = first.sortOrder;
            first.sortOrder = second.sortOrder;
            second.sortOrder = order;
            customCategoryDao.updateSortOrder(first.name, first.sortOrder);
            customCategoryDao.updateSortOrder(second.name, second.sortOrder);
            return null;
        }));
    }

    /** 确保自定义分类在定义表中存在（保持排序稳定）。 */
    private void ensureCustomCategory(String name, long now) {
        if (customCategoryDao.find(name) != null) {
            return;
        }
        CustomCategoryEntity entity = new CustomCategoryEntity();
        entity.name = name;
        entity.sortOrder = customCategoryDao.getAll().size();
        entity.createdAt = now;
        customCategoryDao.insert(entity);
    }

    /** 只删除并重写源分类，用户分类永不因刷新被删除。 */
    private void replaceCategories(long feedId, List<String> categories) {
        feedDao.deleteCategoriesByOrigin(feedId, CategoryTag.ORIGIN_FEED);
        if (categories == null) {
            return;
        }
        for (String category : categories) {
            if (category == null || category.trim().isEmpty()) {
                continue;
            }
            FeedCategoryEntity entity = new FeedCategoryEntity();
            entity.feedId = feedId;
            entity.category = category.trim();
            entity.origin = CategoryTag.ORIGIN_FEED;
            feedDao.insertCategory(entity);
        }
    }

    private UpsertOutcome upsertEpisodes(long feedId, List<Episode> episodes, long now) {
        return upsertEpisodes(feedId, episodes, now, false);
    }

    /**
     * 返回本次新增剧集的 id 列表与本次响应中仍有效的 guid 列表（刷新入库与收件箱共用）。
     *
     * <p>跨源切换时不同源可能给出不同 guid，启用兜底去重避免同一剧集重复入库与重复进入收件箱；
     * 去重命中的剧集使用本地既有 guid 参与“消失剧集”判定，避免误标为不在订阅源中。
     */
    private UpsertOutcome upsertEpisodes(long feedId, List<Episode> episodes, long now,
                                         boolean dedupAcrossSources) {
        List<Long> addedIds = new ArrayList<>();
        List<String> effectiveGuids = new ArrayList<>();
        if (episodes == null) {
            return new UpsertOutcome(addedIds, effectiveGuids);
        }
        Map<String, String> mediaToGuid = null;
        Map<String, String> titleDateToGuid = null;
        if (dedupAcrossSources) {
            mediaToGuid = new HashMap<>();
            titleDateToGuid = new HashMap<>();
            for (EpisodeEntity existing : episodeDao.getByFeed(feedId)) {
                if (existing.enclosureUrl != null && !existing.enclosureUrl.trim().isEmpty()) {
                    mediaToGuid.put(existing.enclosureUrl.trim(), existing.guid);
                }
                if (existing.title != null && existing.publishedAt != null) {
                    String key = existing.title.trim() + '|' + existing.publishedAt;
                    titleDateToGuid.put(key, existing.guid);
                }
            }
        }
        for (Episode episode : episodes) {
            EpisodeEntity existing = episodeDao.findByGuid(feedId, episode.guid);
            EpisodeEntity entity = DomainMappers.toEntity(episode, feedId, now);
            if (existing == null) {
                String duplicateGuid = dedupAcrossSources
                        ? findCrossSourceDuplicate(episode, mediaToGuid, titleDateToGuid) : null;
                if (duplicateGuid != null) {
                    effectiveGuids.add(duplicateGuid);
                    continue;
                }
                long id = episodeDao.insert(entity);
                addedIds.add(id > 0 ? id : episodeDao.findByGuid(feedId, episode.guid).id);
                effectiveGuids.add(episode.guid);
                if (dedupAcrossSources) {
                    if (entity.enclosureUrl != null && !entity.enclosureUrl.trim().isEmpty()) {
                        mediaToGuid.put(entity.enclosureUrl.trim(), episode.guid);
                    }
                    if (entity.title != null && entity.publishedAt != null) {
                        String key = entity.title.trim() + '|' + entity.publishedAt;
                        titleDateToGuid.put(key, episode.guid);
                    }
                }
            } else {
                entity.id = existing.id;
                entity.addedAt = existing.addedAt;
                entity.favorite = existing.favorite;
                entity.inFeed = true;
                episodeDao.update(entity);
                effectiveGuids.add(episode.guid);
            }
        }
        return new UpsertOutcome(addedIds, effectiveGuids);
    }

    private static String findCrossSourceDuplicate(Episode episode, Map<String, String> mediaToGuid,
                                                   Map<String, String> titleDateToGuid) {
        if (episode.enclosureUrl != null && !episode.enclosureUrl.trim().isEmpty()) {
            String guid = mediaToGuid.get(episode.enclosureUrl.trim());
            if (guid != null) {
                return guid;
            }
        }
        if (episode.title != null && episode.publishedAt != null) {
            return titleDateToGuid.get(episode.title.trim() + '|' + episode.publishedAt);
        }
        return null;
    }

    /** 在刷新事务内把新增剧集写入收件箱（时间与基线比较）。 */
    private void insertInboxEntries(List<Long> addedIds, long receivedAt) {
        if (addedIds == null || addedIds.isEmpty()) {
            return;
        }
        long baseline = inboxBaseline();
        for (long episodeId : addedIds) {
            inboxDao.insertIfEligible(episodeId, baseline, receivedAt);
        }
    }

    /** 读取收件箱基线；未配置时返回 0（新安装用户的默认行为）。 */
    private long inboxBaseline() {
        AppMetaEntity meta = appMetaDao.find(InboxRepositoryImpl.BASELINE_KEY);
        if (meta == null || meta.value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(meta.value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private int markMissing(long feedId, List<String> guids, long now) {
        if (guids == null || guids.isEmpty()) {
            return 0;
        }
        return episodeDao.markMissing(feedId, guids, now);
    }

    /** 合并订阅、未听数量与最近剧集时间。 */
    private void rebuildFeedSummaries() {
        List<FeedSummary> result = new ArrayList<>(latestFeeds.size());
        for (Feed feed : latestFeeds) {
            Integer unread = latestUnreadCounts.get(feed.id);
            result.add(new FeedSummary(feed, unread == null ? 0 : unread,
                    latestEpisodeTimes.get(feed.id)));
        }
        feedSummaries.setValue(result);
    }

    /** 尽力删除文件，失败不影响其它数据。 */
    private static void deleteQuietly(String path) {
        if (path == null || path.trim().isEmpty()) {
            return;
        }
        try {
            File file = new File(path);
            if (file.exists()) {
                file.delete();
            }
        } catch (RuntimeException ignored) {
            // 文件清理失败不阻断取消订阅流程
        }
    }

    private void rebuildCategories() {
        List<Category> result = new ArrayList<>();
        for (CategoryCount count : latestCategoryCounts) {
            result.add(new Category(count.category, count.feedCount));
        }
        if (latestUncategorizedCount > 0) {
            result.add(new Category(Category.UNCLASSIFIED, latestUncategorizedCount));
        }
        categories.setValue(result);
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

    private void write(Runnable task) {
        try {
            writeQueue.submitAndWait(() -> {
                task.run();
                return null;
            });
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("写操作失败", e);
        }
    }

    /** 订阅列表：合并订阅与分类两张表，随 Room 失效自动刷新。 */
    private final class FeedListLiveData extends MediatorLiveData<List<Feed>> {

        private final List<FeedEntity> feedEntities = new ArrayList<>();
        private final Map<Long, List<String>> categoriesByFeed = new HashMap<>();

        FeedListLiveData(LiveData<List<FeedEntity>> source) {
            addSource(source, entities -> {
                feedEntities.clear();
                if (entities != null) {
                    feedEntities.addAll(entities);
                }
                rebuild();
            });
            addSource(feedDao.observeAllCategories(), rows -> {
                categoriesByFeed.clear();
                if (rows != null) {
                    for (FeedCategoryEntity row : rows) {
                        List<String> names = categoriesByFeed.get(row.feedId);
                        if (names == null) {
                            names = new ArrayList<>();
                            categoriesByFeed.put(row.feedId, names);
                        }
                        if (!names.contains(row.category)) {
                            names.add(row.category);
                        }
                    }
                }
                rebuild();
            });
        }

        private void rebuild() {
            List<Feed> result = new ArrayList<>(feedEntities.size());
            for (FeedEntity entity : feedEntities) {
                result.add(DomainMappers.toDomain(entity, categoriesByFeed.get(entity.id)));
            }
            setValue(result);
        }
    }

    /** 剧集写入结果：新增 id + 本次响应中仍有效的 guid。 */
    private static final class UpsertOutcome {
        private final List<Long> addedIds;
        private final List<String> effectiveGuids;

        UpsertOutcome(List<Long> addedIds, List<String> effectiveGuids) {
            this.addedIds = addedIds;
            this.effectiveGuids = effectiveGuids;
        }
    }

    /** 刷新计数。 */
    private static final class RefreshCounts {

        private final int added;
        private final int updated;
        private final int missing;

        RefreshCounts(int added, int updated, int missing) {
            this.added = added;
            this.updated = updated;
            this.missing = missing;
        }
    }
}
