package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.NotesDao;
import com.localpodcast.core.database.entity.BookmarkEntity;
import com.localpodcast.core.database.entity.ClipEntity;
import com.localpodcast.core.database.entity.EpisodeNoteEntity;
import com.localpodcast.core.database.entity.EpisodeRelationEntity;
import com.localpodcast.core.database.entity.EpisodeTagEntity;
import com.localpodcast.core.database.entity.NoteImageEntity;
import com.localpodcast.core.database.entity.NoteTagEntity;
import com.localpodcast.core.database.entity.RelationRow;
import com.localpodcast.core.database.entity.TagEntity;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Clip;
import com.localpodcast.core.model.EpisodeNote;
import com.localpodcast.core.model.EpisodeRelation;
import com.localpodcast.core.model.NoteImage;
import com.localpodcast.core.model.Tag;
import com.localpodcast.core.model.repository.NotesRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * 笔记相关仓储实现：读走 Room LiveData，所有写操作进入 {@link WriteQueue} 串行执行。
 */
public final class NotesRepositoryImpl implements NotesRepository {

    private final AppDatabase database;
    private final NotesDao dao;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public NotesRepositoryImpl(AppDatabase database, WriteQueue writeQueue, Clock clock) {
        this.database = database;
        this.dao = database.notesDao();
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    // —— 时间点书签 ——

    @Override
    public LiveData<List<Bookmark>> observeBookmarks(long episodeId) {
        return Transformations.map(dao.observeBookmarks(episodeId), entities -> {
            if (entities == null) {
                return Collections.emptyList();
            }
            List<Bookmark> result = new ArrayList<>(entities.size());
            for (BookmarkEntity entity : entities) {
                result.add(toModel(entity));
            }
            return result;
        });
    }

    @Override
    public long addBookmark(long episodeId, long positionMs, String title, String note) {
        long now = clock.nowMillis();
        return writeValue(() -> {
            BookmarkEntity entity = new BookmarkEntity();
            entity.episodeId = episodeId;
            entity.positionMs = Math.max(0L, positionMs);
            entity.title = title == null ? "" : title.trim();
            entity.note = note == null ? "" : note.trim();
            entity.createdAt = now;
            entity.updatedAt = now;
            return dao.insertBookmark(entity);
        });
    }

    @Override
    public void updateBookmark(long bookmarkId, String title, String note) {
        long now = clock.nowMillis();
        write(() -> dao.updateBookmark(bookmarkId,
                title == null ? "" : title.trim(), note == null ? "" : note.trim(), now));
    }

    @Override
    public void deleteBookmark(long bookmarkId) {
        write(() -> dao.deleteBookmark(bookmarkId));
    }

    // —— 听后笔记 ——

    @Override
    public LiveData<EpisodeNote> observeNote(long episodeId) {
        return Transformations.map(dao.observeNote(episodeId), NotesRepositoryImpl::toModel);
    }

    @Override
    public EpisodeNote findNote(long episodeId) {
        return toModel(dao.findNote(episodeId));
    }

    @Override
    public void saveNote(long episodeId, String content) {
        long now = clock.nowMillis();
        write(() -> {
            EpisodeNoteEntity entity = new EpisodeNoteEntity();
            entity.episodeId = episodeId;
            entity.content = content == null ? "" : content;
            entity.updatedAt = now;
            dao.upsertNote(entity);
        });
    }

    // —— 标签管理 ——

    @Override
    public LiveData<List<Tag>> observeAllTags() {
        return Transformations.map(dao.observeAllTags(), NotesRepositoryImpl::toTags);
    }

    @Override
    public List<Tag> findAllTags() {
        return toTags(dao.getAllTags());
    }

    @Override
    public long createTag(String name, String color) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("标签名称不能为空");
        }
        long now = clock.nowMillis();
        return writeValue(() -> {
            if (dao.findTagByName(trimmed) != null) {
                throw new IllegalArgumentException("标签已存在");
            }
            TagEntity entity = new TagEntity();
            entity.name = trimmed;
            entity.color = color == null ? "" : color.trim();
            entity.createdAt = now;
            return dao.insertTag(entity);
        });
    }

    @Override
    public void renameTag(long tagId, String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("标签名称不能为空");
        }
        write(() -> {
            TagEntity existing = dao.findTagByName(trimmed);
            if (existing != null && existing.id != tagId) {
                throw new IllegalArgumentException("标签已存在");
            }
            dao.renameTag(tagId, trimmed);
        });
    }

    @Override
    public void deleteTag(long tagId) {
        write(() -> dao.deleteTag(tagId));
    }

    @Override
    public LiveData<List<Tag>> observeTagsForNote(long episodeId) {
        return Transformations.map(dao.observeTagsForNote(episodeId), NotesRepositoryImpl::toTags);
    }

    @Override
    public LiveData<List<Tag>> observeTagsForEpisode(long episodeId) {
        return Transformations.map(dao.observeTagsForEpisode(episodeId),
                NotesRepositoryImpl::toTags);
    }

    @Override
    public void assignTagToNote(long episodeId, long tagId) {
        long now = clock.nowMillis();
        write(() -> {
            if (dao.findNote(episodeId) == null) {
                EpisodeNoteEntity note = new EpisodeNoteEntity();
                note.episodeId = episodeId;
                note.content = "";
                note.updatedAt = now;
                dao.upsertNote(note);
            }
            NoteTagEntity entity = new NoteTagEntity();
            entity.episodeId = episodeId;
            entity.tagId = tagId;
            dao.insertNoteTag(entity);
        });
    }

    @Override
    public void removeTagFromNote(long episodeId, long tagId) {
        write(() -> dao.deleteNoteTag(episodeId, tagId));
    }

    @Override
    public void assignTagToEpisode(long episodeId, long tagId) {
        write(() -> {
            EpisodeTagEntity entity = new EpisodeTagEntity();
            entity.episodeId = episodeId;
            entity.tagId = tagId;
            dao.insertEpisodeTag(entity);
        });
    }

    @Override
    public void removeTagFromEpisode(long episodeId, long tagId) {
        write(() -> dao.deleteEpisodeTag(episodeId, tagId));
    }

    // —— 精彩片段剪藏 ——

    @Override
    public LiveData<List<Clip>> observeClips(long episodeId) {
        return Transformations.map(dao.observeClips(episodeId), entities -> {
            if (entities == null) {
                return Collections.emptyList();
            }
            List<Clip> result = new ArrayList<>(entities.size());
            for (ClipEntity entity : entities) {
                result.add(toModel(entity));
            }
            return result;
        });
    }

    @Override
    public long addClip(long episodeId, long startMs, long endMs, String title, String note) {
        validateClipRange(startMs, endMs);
        long now = clock.nowMillis();
        return writeValue(() -> {
            ClipEntity entity = new ClipEntity();
            entity.episodeId = episodeId;
            entity.startMs = startMs;
            entity.endMs = endMs;
            entity.title = title == null ? "" : title.trim();
            entity.note = note == null ? "" : note.trim();
            entity.createdAt = now;
            entity.updatedAt = now;
            return dao.insertClip(entity);
        });
    }

    @Override
    public void updateClip(long clipId, long startMs, long endMs, String title, String note) {
        validateClipRange(startMs, endMs);
        long now = clock.nowMillis();
        write(() -> dao.updateClip(clipId, startMs, endMs,
                title == null ? "" : title.trim(), note == null ? "" : note.trim(), now));
    }

    @Override
    public void deleteClip(long clipId) {
        write(() -> dao.deleteClip(clipId));
    }

    private static void validateClipRange(long startMs, long endMs) {
        if (startMs < 0L || endMs <= startMs) {
            throw new IllegalArgumentException("片段开始时间必须早于结束时间");
        }
    }

    // —— 图片附件 ——

    @Override
    public LiveData<List<NoteImage>> observeImages(long episodeId) {
        return Transformations.map(dao.observeImages(episodeId), entities -> {
            if (entities == null) {
                return Collections.emptyList();
            }
            List<NoteImage> result = new ArrayList<>(entities.size());
            for (NoteImageEntity entity : entities) {
                result.add(toModel(entity));
            }
            return result;
        });
    }

    @Override
    public long addImage(long episodeId, String localPath, String mimeType, long sizeBytes) {
        long now = clock.nowMillis();
        return writeValue(() -> {
            if (dao.findNote(episodeId) == null) {
                EpisodeNoteEntity note = new EpisodeNoteEntity();
                note.episodeId = episodeId;
                note.content = "";
                note.updatedAt = now;
                dao.upsertNote(note);
            }
            NoteImageEntity entity = new NoteImageEntity();
            entity.episodeId = episodeId;
            entity.localPath = localPath == null ? "" : localPath;
            entity.mimeType = mimeType == null ? "" : mimeType;
            entity.sizeBytes = Math.max(0L, sizeBytes);
            entity.createdAt = now;
            return dao.insertImage(entity);
        });
    }

    @Override
    public String deleteImage(long imageId) {
        return writeValue(() -> {
            NoteImageEntity entity = dao.findImageById(imageId);
            if (entity == null) {
                return null;
            }
            dao.deleteImage(imageId);
            return entity.localPath;
        });
    }

    // —— 笔记关联 ——

    @Override
    public LiveData<List<EpisodeRelation>> observeRelations(long episodeId) {
        return Transformations.map(dao.observeRelations(episodeId), rows -> {
            if (rows == null) {
                return Collections.emptyList();
            }
            List<EpisodeRelation> result = new ArrayList<>(rows.size());
            for (RelationRow row : rows) {
                result.add(new EpisodeRelation(row.id, row.episodeId, row.relatedEpisodeId,
                        row.relatedTitle, row.note, row.createdAt));
            }
            return result;
        });
    }

    @Override
    public long addRelation(long episodeId, long relatedEpisodeId, String note) {
        if (episodeId <= 0L || relatedEpisodeId <= 0L) {
            throw new IllegalArgumentException("剧集不存在");
        }
        if (episodeId == relatedEpisodeId) {
            throw new IllegalArgumentException("不能关联当前剧集自身");
        }
        long now = clock.nowMillis();
        return writeValue(() -> {
            if (database.episodeDao().findById(episodeId) == null
                    || database.episodeDao().findById(relatedEpisodeId) == null) {
                throw new IllegalArgumentException("剧集不存在");
            }
            if (dao.findRelationBetween(episodeId, relatedEpisodeId) != null) {
                throw new IllegalArgumentException("已存在相同关联");
            }
            EpisodeRelationEntity entity = new EpisodeRelationEntity();
            entity.fromEpisodeId = episodeId;
            entity.toEpisodeId = relatedEpisodeId;
            entity.note = note == null ? "" : note.trim();
            entity.createdAt = now;
            return dao.insertRelation(entity);
        });
    }

    @Override
    public void deleteRelation(long relationId) {
        write(() -> dao.deleteRelation(relationId));
    }

    // —— 映射与写队列辅助 ——

    private static Bookmark toModel(BookmarkEntity entity) {
        return new Bookmark(entity.id, entity.episodeId, entity.positionMs, entity.title,
                entity.note, entity.createdAt, entity.updatedAt);
    }

    private static EpisodeNote toModel(EpisodeNoteEntity entity) {
        if (entity == null) {
            return null;
        }
        return new EpisodeNote(entity.episodeId, entity.content, entity.updatedAt);
    }

    private static Clip toModel(ClipEntity entity) {
        return new Clip(entity.id, entity.episodeId, entity.startMs, entity.endMs, entity.title,
                entity.note, entity.createdAt, entity.updatedAt);
    }

    private static NoteImage toModel(NoteImageEntity entity) {
        return new NoteImage(entity.id, entity.episodeId, entity.localPath, entity.mimeType,
                entity.sizeBytes, entity.createdAt);
    }

    private static List<Tag> toTags(List<TagEntity> entities) {
        if (entities == null) {
            return Collections.emptyList();
        }
        List<Tag> result = new ArrayList<>(entities.size());
        for (TagEntity entity : entities) {
            result.add(new Tag(entity.id, entity.name, entity.color, entity.createdAt));
        }
        return result;
    }

    private void write(Runnable task) {
        writeValue(() -> {
            task.run();
            return null;
        });
    }

    private <T> T writeValue(Callable<T> task) {
        try {
            return writeQueue.submitAndWait(task);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new IllegalStateException("写操作失败", cause == null ? e : cause);
        }
    }
}
