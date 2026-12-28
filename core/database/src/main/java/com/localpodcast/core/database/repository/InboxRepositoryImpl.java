package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.AppMetaDao;
import com.localpodcast.core.database.dao.InboxDao;
import com.localpodcast.core.database.entity.AppMetaEntity;
import com.localpodcast.core.database.entity.InboxRow;
import com.localpodcast.core.database.mapper.DomainMappers;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.InboxItem;
import com.localpodcast.core.model.repository.InboxRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 收件箱仓库实现：读走 Room LiveData，写经 {@link WriteQueue} 串行执行。
 */
public final class InboxRepositoryImpl implements InboxRepository {

    /** 收件箱基线在 {@code app_meta} 中的键名。 */
    public static final String BASELINE_KEY = "inbox_baseline_at";

    /** 每页条数。 */
    public static final int PAGE_SIZE = 20;

    private final InboxDao inboxDao;
    private final AppMetaDao appMetaDao;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public InboxRepositoryImpl(AppDatabase database, WriteQueue writeQueue, Clock clock) {
        this.inboxDao = database.inboxDao();
        this.appMetaDao = database.appMetaDao();
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    @Override
    public LiveData<List<InboxItem>> observeInbox(long feedId, String category, int limit, int offset) {
        return Transformations.map(inboxDao.observeInbox(feedId, category, Category.UNCLASSIFIED,
                limit, offset), InboxRepositoryImpl::mapRows);
    }

    @Override
    public LiveData<Integer> observeUnreadCount() {
        return inboxDao.observeUnreadCount();
    }

    @Override
    public void archive(long episodeId) {
        long now = clock.nowMillis();
        write(() -> inboxDao.archive(episodeId, now));
    }

    @Override
    public void archiveAll() {
        long now = clock.nowMillis();
        write(() -> inboxDao.archiveAll(now));
    }

    @Override
    public void restore(long episodeId) {
        write(() -> inboxDao.restore(episodeId));
    }

    @Override
    public void setBaseline(long timestamp) {
        write(() -> {
            AppMetaEntity meta = new AppMetaEntity();
            meta.key = BASELINE_KEY;
            meta.value = String.valueOf(timestamp);
            appMetaDao.upsert(meta);
        });
    }

    @Override
    public long getBaseline() {
        AppMetaEntity meta = appMetaDao.find(BASELINE_KEY);
        if (meta == null || meta.value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(meta.value);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static List<InboxItem> mapRows(List<InboxRow> rows) {
        if (rows == null) {
            return Collections.emptyList();
        }
        List<InboxItem> result = new ArrayList<>(rows.size());
        for (InboxRow row : rows) {
            result.add(new InboxItem(
                    DomainMappers.toDomain(row.episode),
                    row.feedTitle,
                    row.feedImageUrl,
                    Boolean.TRUE.equals(row.completed),
                    parseState(row.downloadState),
                    row.receivedAt,
                    row.archivedAt));
        }
        return result;
    }

    private static DownloadState parseState(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return DownloadState.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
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
