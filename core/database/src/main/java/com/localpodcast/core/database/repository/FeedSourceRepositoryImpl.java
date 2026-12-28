package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.text.UrlNormalizer;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.FeedSourceDao;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.FeedSourceEntity;
import com.localpodcast.core.model.FeedHealth;
import com.localpodcast.core.model.FeedSource;
import com.localpodcast.core.model.FeedSourceResult;
import com.localpodcast.core.model.FetchResult;
import com.localpodcast.core.model.ParseResult;
import com.localpodcast.core.model.repository.FeedSourceRepository;
import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.parser.FeedParser;

import java.util.ArrayList;
import java.util.List;

/**
 * 多 RSS 源管理实现：主源地址始终同步在 {@code feeds.url}，保证 OPML 与取消订阅逻辑不变。
 */
public final class FeedSourceRepositoryImpl implements FeedSourceRepository {

    private final AppDatabase database;
    private final FeedSourceDao sourceDao;
    private final FeedHttpClient httpClient;
    private final FeedParser parser;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public FeedSourceRepositoryImpl(AppDatabase database, FeedHttpClient httpClient,
                                    FeedParser parser, WriteQueue writeQueue, Clock clock) {
        this.database = database;
        this.sourceDao = database.feedSourceDao();
        this.httpClient = httpClient;
        this.parser = parser;
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    @Override
    public LiveData<List<FeedSource>> observeSources(long feedId) {
        return Transformations.map(sourceDao.observeByFeed(feedId),
                FeedSourceRepositoryImpl::map);
    }

    @Override
    public List<FeedSource> getSources(long feedId) {
        return map(sourceDao.getByFeed(feedId));
    }

    @Override
    public FeedSourceResult addSource(long feedId, String rawUrl) {
        FeedEntity feed = database.feedDao().findById(feedId);
        if (feed == null) {
            return FeedSourceResult.failed("订阅不存在");
        }
        String normalized = UrlNormalizer.normalize(rawUrl);
        if (normalized == null) {
            return FeedSourceResult.invalidUrl("订阅地址无效，请使用 http/https 链接");
        }
        if (sourceDao.findByUrl(normalized) != null || database.feedDao().findByUrl(normalized) != null) {
            return FeedSourceResult.duplicate();
        }
        FetchResult fetch = httpClient.fetch(normalized, null, null);
        if (fetch.isError()) {
            return FeedSourceResult.failed(fetch.getErrorMessage());
        }
        ParseResult parsed = parser.parse(fetch.getBody(), normalized);
        if (!parsed.isSuccess()) {
            return FeedSourceResult.failed(parsed.getErrorMessage());
        }
        long now = clock.nowMillis();
        Long id = write(() -> database.runInTransaction(() -> {
            List<FeedSourceEntity> existing = sourceDao.getByFeed(feedId);
            int maxPriority = -1;
            for (FeedSourceEntity source : existing) {
                maxPriority = Math.max(maxPriority, source.priority);
            }
            FeedSourceEntity entity = new FeedSourceEntity();
            entity.feedId = feedId;
            entity.url = normalized;
            entity.priority = maxPriority + 1;
            entity.status = FeedSourceEntity.STATUS_STANDBY;
            entity.etag = fetch.getEtag();
            entity.lastModified = fetch.getLastModified();
            entity.lastSuccessAt = now;
            return sourceDao.insert(entity);
        }));
        return id == null || id <= 0L ? FeedSourceResult.duplicate() : FeedSourceResult.success(id);
    }

    @Override
    public boolean setPrimarySource(long feedId, long sourceId) {
        long now = clock.nowMillis();
        Boolean changed = write(() -> database.runInTransaction(() -> {
            FeedSourceEntity target = sourceDao.findById(feedId, sourceId);
            if (target == null) {
                return false;
            }
            promoteSource(database, feedId, sourceId, now);
            return true;
        }));
        return Boolean.TRUE.equals(changed);
    }

    @Override
    public boolean removeSource(long feedId, long sourceId) {
        Integer deleted = write(() -> database.runInTransaction(() -> {
            FeedSourceEntity target = sourceDao.findById(feedId, sourceId);
            if (target == null) {
                return 0;
            }
            List<FeedSourceEntity> all = sourceDao.getByFeed(feedId);
            if (all.size() <= 1 || FeedSourceEntity.STATUS_ACTIVE.equals(target.status)) {
                return 0;
            }
            return sourceDao.delete(feedId, sourceId);
        }));
        return deleted != null && deleted > 0;
    }

    @Override
    public FeedSourceResult testSource(long feedId, long sourceId) {
        FeedSourceEntity source = sourceDao.findById(feedId, sourceId);
        if (source == null) {
            return FeedSourceResult.failed("订阅源不存在");
        }
        FetchResult fetch = httpClient.fetch(source.url, source.etag, source.lastModified);
        if (fetch.isNotModified() || fetch.isSuccess()) {
            ParseResult parsed = fetch.isNotModified() ? null : parser.parse(fetch.getBody(), source.url);
            if (parsed != null && !parsed.isSuccess()) {
                recordFailure(source, parsed.getErrorMessage(), FeedHealth.parseError().name());
                return FeedSourceResult.failed(parsed.getErrorMessage());
            }
            long now = clock.nowMillis();
            write(() -> sourceDao.updateState(source.id,
                    FeedSourceEntity.STATUS_ACTIVE.equals(source.status)
                            ? FeedSourceEntity.STATUS_ACTIVE : FeedSourceEntity.STATUS_STANDBY,
                    null, now,
                    fetch.isNotModified() ? source.etag : fetch.getEtag(),
                    fetch.isNotModified() ? source.lastModified : fetch.getLastModified()));
            return FeedSourceResult.success(source.id);
        }
        String category = FeedHealth.categorize(fetch.getErrorType(), fetch.getHttpCode()).name();
        recordFailure(source, fetch.getErrorMessage(), category);
        return FeedSourceResult.failed(fetch.getErrorMessage());
    }

    private void recordFailure(FeedSourceEntity source, String error, String category) {
        String status = FeedHealth.ErrorCategory.INVALID.name().equals(category)
                ? FeedSourceEntity.STATUS_BROKEN : source.status;
        write(() -> sourceDao.updateState(source.id, status,
                error + "（" + category + "）", source.lastSuccessAt, source.etag, source.lastModified));
    }

    /**
     * 把指定源提升为主源：同步 feeds.url / etag / last_modified，并调整优先级与状态。
     *
     * <p>必须在 Room 事务内调用；供主动设主源与刷新故障转移共用。
     */
    public static void promoteSource(AppDatabase database, long feedId, long sourceId, long now) {
        FeedSourceDao dao = database.feedSourceDao();
        FeedSourceEntity target = dao.findById(feedId, sourceId);
        if (target == null) {
            return;
        }
        FeedEntity feed = database.feedDao().findById(feedId);
        if (feed == null) {
            return;
        }
        int minPriority = Integer.MAX_VALUE;
        for (FeedSourceEntity item : dao.getByFeed(feedId)) {
            minPriority = Math.min(minPriority, item.priority);
        }
        dao.updatePriority(target.id, minPriority - 1);
        dao.updateState(target.id, FeedSourceEntity.STATUS_ACTIVE, null, now,
                target.etag, target.lastModified);
        dao.markOthersStatus(feedId, target.id, FeedSourceEntity.STATUS_STANDBY);
        database.feedDao().updatePrimaryUrl(feedId, target.url, target.etag, target.lastModified, now);
    }

    /** 为新建/导入的订阅写入初始主源记录。 */
    public static void seedPrimarySource(AppDatabase database, long feedId, long now) {
        FeedEntity feed = database.feedDao().findById(feedId);
        if (feed == null || database.feedSourceDao().findByUrl(feed.url) != null) {
            return;
        }
        FeedSourceEntity entity = new FeedSourceEntity();
        entity.feedId = feedId;
        entity.url = feed.url;
        entity.priority = 0;
        entity.status = FeedSourceEntity.STATUS_ACTIVE;
        entity.etag = feed.etag;
        entity.lastModified = feed.lastModified;
        entity.lastError = feed.lastError;
        entity.lastSuccessAt = feed.lastSuccessAt == null ? now : feed.lastSuccessAt;
        database.feedSourceDao().insert(entity);
    }

    private static List<FeedSource> map(List<FeedSourceEntity> entities) {
        List<FeedSource> result = new ArrayList<>();
        if (entities == null) {
            return result;
        }
        for (FeedSourceEntity entity : entities) {
            result.add(new FeedSource(entity.id, entity.feedId, entity.url, entity.priority,
                    entity.status, entity.lastError, entity.lastSuccessAt));
        }
        return result;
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
}
