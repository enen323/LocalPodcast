package com.localpodcast.feature.notes;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.file.NoteImageStore;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Clip;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeNote;
import com.localpodcast.core.model.EpisodeRelation;
import com.localpodcast.core.model.NoteImage;
import com.localpodcast.core.model.Tag;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.NotesRepository;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 笔记与收藏页 ViewModel：书签、笔记、标签、图片附件、片段剪藏与节目关联。
 */
@HiltViewModel
public class EpisodeNotesViewModel extends ViewModel {

    /** 笔记已保存提示。 */
    public static final String MSG_NOTE_SAVED = "笔记已保存";
    /** 书签已添加提示。 */
    public static final String MSG_BOOKMARK_SAVED = "书签已添加";
    /** 片段已保存提示。 */
    public static final String MSG_CLIP_SAVED = "片段已保存";
    /** 片段时间非法提示。 */
    public static final String MSG_CLIP_INVALID = "片段结束时间必须晚于开始时间";
    /** 图片读取失败提示。 */
    public static final String MSG_IMAGE_FAILED = "无法读取所选图片";
    /** 图片已添加提示。 */
    public static final String MSG_IMAGE_ADDED = "图片已添加";
    /** 关联已添加提示。 */
    public static final String MSG_RELATION_ADDED = "关联已添加";
    /** 关联失败提示。 */
    public static final String MSG_RELATION_FAILED = "无法添加关联";
    /** 标签操作失败提示。 */
    public static final String MSG_TAG_FAILED = "标签操作失败";

    private final NotesRepository notesRepository;
    private final EpisodeRepository episodeRepository;
    private final NoteImageStore imageStore;
    private final TaskRunner taskRunner;

    private final MutableLiveData<Long> episodeId = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    private final LiveData<List<Bookmark>> bookmarks;
    private final LiveData<EpisodeNote> note;
    private final LiveData<List<Tag>> noteTags;
    private final LiveData<List<Tag>> episodeTags;
    private final LiveData<List<Clip>> clips;
    private final LiveData<List<NoteImage>> images;
    private final LiveData<List<EpisodeRelation>> relations;
    private final LiveData<List<Tag>> allTags;
    private final LiveData<List<Episode>> allEpisodes;

    @Inject
    public EpisodeNotesViewModel(NotesRepository notesRepository,
                                 EpisodeRepository episodeRepository,
                                 NoteImageStore imageStore,
                                 TaskRunner taskRunner) {
        this.notesRepository = notesRepository;
        this.episodeRepository = episodeRepository;
        this.imageStore = imageStore;
        this.taskRunner = taskRunner;
        this.bookmarks = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(Collections.emptyList())
                : notesRepository.observeBookmarks(id));
        this.note = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(null)
                : notesRepository.observeNote(id));
        this.noteTags = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(Collections.emptyList())
                : notesRepository.observeTagsForNote(id));
        this.episodeTags = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(Collections.emptyList())
                : notesRepository.observeTagsForEpisode(id));
        this.clips = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(Collections.emptyList())
                : notesRepository.observeClips(id));
        this.images = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(Collections.emptyList())
                : notesRepository.observeImages(id));
        this.relations = Transformations.switchMap(episodeId, id -> id == null
                ? new MutableLiveData<>(Collections.emptyList())
                : notesRepository.observeRelations(id));
        this.allTags = notesRepository.observeAllTags();
        this.allEpisodes = episodeRepository == null ? new MutableLiveData<>(Collections.emptyList())
                : episodeRepository.observeAllEpisodes(200, 0);
    }

    /** 绑定当前剧集。 */
    public void init(long episodeIdValue) {
        Long current = episodeId.getValue();
        if (current == null || current != episodeIdValue) {
            episodeId.setValue(episodeIdValue);
        }
    }

    public long getEpisodeId() {
        Long current = episodeId.getValue();
        return current == null ? 0L : current;
    }

    public LiveData<List<Bookmark>> getBookmarks() {
        return bookmarks;
    }

    public LiveData<EpisodeNote> getNote() {
        return note;
    }

    /** 全部可选标签。 */
    public LiveData<List<Tag>> getAllTags() {
        return allTags;
    }

    /** 可用于建立关联的全部剧集。 */
    public LiveData<List<Episode>> getAllEpisodes() {
        return allEpisodes;
    }

    public LiveData<List<Tag>> getNoteTags() {
        return noteTags;
    }

    public LiveData<List<Tag>> getEpisodeTags() {
        return episodeTags;
    }

    public LiveData<List<Clip>> getClips() {
        return clips;
    }

    public LiveData<List<NoteImage>> getImages() {
        return images;
    }

    public LiveData<List<EpisodeRelation>> getRelations() {
        return relations;
    }

    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 保存听后笔记。 */
    public void saveNote(String content) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            notesRepository.saveNote(id, content);
            postMessage(MSG_NOTE_SAVED);
        });
    }

    /** 添加时间点书签（位置小于 0 按 0 记录）。 */
    public void addBookmark(long positionMs, String title, String note) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            notesRepository.addBookmark(id, positionMs, title, note);
            postMessage(MSG_BOOKMARK_SAVED);
        });
    }

    /** 删除书签。 */
    public void deleteBookmark(long bookmarkId) {
        taskRunner.execute(() -> notesRepository.deleteBookmark(bookmarkId));
    }

    /** 添加片段剪藏；起止时间非法时通过消息提示。 */
    public void addClip(long startMs, long endMs, String title, String note) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            try {
                notesRepository.addClip(id, startMs, endMs, title, note);
                postMessage(MSG_CLIP_SAVED);
            } catch (IllegalArgumentException e) {
                postMessage(MSG_CLIP_INVALID);
            }
        });
    }

    /** 删除片段。 */
    public void deleteClip(long clipId) {
        taskRunner.execute(() -> notesRepository.deleteClip(clipId));
    }

    /** 导入并记录图片附件。 */
    public void addImage(Uri uri, String mimeType) {
        long id = getEpisodeId();
        if (id <= 0L || imageStore == null) {
            return;
        }
        taskRunner.execute(() -> {
            try {
                NoteImageStore.SavedImage saved = imageStore.importImage(uri, mimeType);
                notesRepository.addImage(id, saved.getLocalPath(), saved.getMimeType(),
                        saved.getSizeBytes());
                postMessage(MSG_IMAGE_ADDED);
            } catch (IOException | RuntimeException e) {
                postMessage(MSG_IMAGE_FAILED);
            }
        });
    }

    /** 删除图片附件记录与本地文件。 */
    public void deleteImage(NoteImage image) {
        if (image == null) {
            return;
        }
        taskRunner.execute(() -> {
            String path = notesRepository.deleteImage(image.getId());
            if (path != null && imageStore != null) {
                imageStore.delete(path);
            }
        });
    }

    /** 给笔记添加标签。 */
    public void addNoteTag(long tagId) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            try {
                notesRepository.assignTagToNote(id, tagId);
            } catch (RuntimeException e) {
                postMessage(MSG_TAG_FAILED);
            }
        });
    }

    /** 移除笔记标签。 */
    public void removeNoteTag(long tagId) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> notesRepository.removeTagFromNote(id, tagId));
    }

    /** 给收藏剧集添加标签。 */
    public void addEpisodeTag(long tagId) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            try {
                notesRepository.assignTagToEpisode(id, tagId);
            } catch (RuntimeException e) {
                postMessage(MSG_TAG_FAILED);
            }
        });
    }

    /** 移除收藏剧集标签。 */
    public void removeEpisodeTag(long tagId) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> notesRepository.removeTagFromEpisode(id, tagId));
    }

    /** 建立节目关联。 */
    public void addRelation(long relatedEpisodeId, String note) {
        long id = getEpisodeId();
        if (id <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            try {
                notesRepository.addRelation(id, relatedEpisodeId, note);
                postMessage(MSG_RELATION_ADDED);
            } catch (IllegalArgumentException e) {
                postMessage(e.getMessage() == null ? MSG_RELATION_FAILED : e.getMessage());
            }
        });
    }

    /** 删除节目关联。 */
    public void deleteRelation(long relationId) {
        taskRunner.execute(() -> notesRepository.deleteRelation(relationId));
    }

    private void postMessage(String message) {
        messages.postValue(new Event<>(message));
    }
}
