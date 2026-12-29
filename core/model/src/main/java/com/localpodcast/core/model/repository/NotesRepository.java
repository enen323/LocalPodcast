package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Clip;
import com.localpodcast.core.model.EpisodeNote;
import com.localpodcast.core.model.EpisodeRelation;
import com.localpodcast.core.model.NoteImage;
import com.localpodcast.core.model.Tag;

import java.util.List;

/**
 * 书签、听后笔记、标签、片段剪藏、图片附件与笔记关联的统一仓储契约。
 *
 * <p>Room 为唯一数据源；写操作由实现方经 WriteQueue 串行提交，读操作返回 LiveData。
 */
public interface NotesRepository {

    // —— 时间点书签 ——

    LiveData<List<Bookmark>> observeBookmarks(long episodeId);

    /** 新增书签并返回 id；时间位置小于 0 时按 0 处理。 */
    long addBookmark(long episodeId, long positionMs, String title, String note);

    void updateBookmark(long bookmarkId, String title, String note);

    void deleteBookmark(long bookmarkId);

    // —— 听后笔记 ——

    LiveData<EpisodeNote> observeNote(long episodeId);

    EpisodeNote findNote(long episodeId);

    /** 保存（覆盖）某期剧集的笔记内容。 */
    void saveNote(long episodeId, String content);

    // —— 标签管理 ——

    LiveData<List<Tag>> observeAllTags();

    List<Tag> findAllTags();

    /** 新建标签并返回 id；名称重复时抛出 IllegalArgumentException。 */
    long createTag(String name, String color);

    void renameTag(long tagId, String name);

    void deleteTag(long tagId);

    LiveData<List<Tag>> observeTagsForNote(long episodeId);

    LiveData<List<Tag>> observeTagsForEpisode(long episodeId);

    void assignTagToNote(long episodeId, long tagId);

    void removeTagFromNote(long episodeId, long tagId);

    void assignTagToEpisode(long episodeId, long tagId);

    void removeTagFromEpisode(long episodeId, long tagId);

    // —— 精彩片段剪藏 ——

    LiveData<List<Clip>> observeClips(long episodeId);

    /** 新增片段；起止时间非法时抛出 IllegalArgumentException。 */
    long addClip(long episodeId, long startMs, long endMs, String title, String note);

    void updateClip(long clipId, long startMs, long endMs, String title, String note);

    void deleteClip(long clipId);

    // —— 图片附件 ——

    LiveData<List<NoteImage>> observeImages(long episodeId);

    long addImage(long episodeId, String localPath, String mimeType, long sizeBytes);

    /** 删除记录并返回被删除的文件路径（无记录时返回 null）。 */
    String deleteImage(long imageId);

    // —— 笔记关联 ——

    LiveData<List<EpisodeRelation>> observeRelations(long episodeId);

    /** 建立两个不同剧集之间的关联并返回 id；自关联或重复时抛出 IllegalArgumentException。 */
    long addRelation(long episodeId, long relatedEpisodeId, String note);

    void deleteRelation(long relationId);
}
