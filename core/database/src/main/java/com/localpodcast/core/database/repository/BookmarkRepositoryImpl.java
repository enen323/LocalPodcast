package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.dao.BookmarkDao;
import com.localpodcast.core.database.entity.BookmarkEntity;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.repository.BookmarkRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * 时间点书签仓库实现。
 *
 * <p>书签写入 {@code bookmarks} 表，所有写操作进入串行写队列。
 */
public final class BookmarkRepositoryImpl implements BookmarkRepository {

    private final BookmarkDao bookmarkDao;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public BookmarkRepositoryImpl(BookmarkDao bookmarkDao, WriteQueue writeQueue, Clock clock) {
        this.bookmarkDao = bookmarkDao;
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    @Override
    public LiveData<List<Bookmark>> observeBookmarks(long episodeId) {
        return Transformations.map(bookmarkDao.observeByEpisode(episodeId), this::toDomainList);
    }

    @Override
    public List<Bookmark> getBookmarks(long episodeId) {
        return toDomainList(bookmarkDao.getByEpisode(episodeId));
    }

    @Override
    public long addBookmark(long episodeId, long positionMs, String note) {
        return write(() -> {
            BookmarkEntity entity = new BookmarkEntity();
            entity.episodeId = episodeId;
            entity.positionMs = Math.max(0L, positionMs);
            entity.note = note == null ? "" : note;
            entity.createdAt = clock.nowMillis();
            return bookmarkDao.insert(entity);
        });
    }

    @Override
    public void deleteBookmark(long bookmarkId) {
        write(() -> {
            bookmarkDao.deleteById(bookmarkId);
            return null;
        });
    }

    private List<Bookmark> toDomainList(List<BookmarkEntity> entities) {
        List<Bookmark> result = new ArrayList<>();
        if (entities == null) {
            return result;
        }
        for (BookmarkEntity entity : entities) {
            result.add(toDomain(entity));
        }
        return result;
    }

    private Bookmark toDomain(BookmarkEntity entity) {
        return new Bookmark(entity.id, entity.episodeId, entity.positionMs, entity.note,
                entity.createdAt);
    }

    private <T> T write(java.util.concurrent.Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("书签写操作失败", e);
        }
    }
}
