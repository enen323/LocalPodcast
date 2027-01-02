package com.localpodcast.core.database.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.localpodcast.core.database.entity.BookmarkEntity;
import com.localpodcast.core.database.entity.ClipEntity;
import com.localpodcast.core.database.entity.EpisodeNoteEntity;
import com.localpodcast.core.database.entity.EpisodeRelationEntity;
import com.localpodcast.core.database.entity.EpisodeTagEntity;
import com.localpodcast.core.database.entity.NoteImageEntity;
import com.localpodcast.core.database.entity.NoteTagEntity;
import com.localpodcast.core.database.entity.RelationRow;
import com.localpodcast.core.database.entity.TagEntity;

import java.util.List;

/**
 * 书签、笔记、标签、片段剪藏、图片附件与节目关联的读写接口。
 */
@Dao
public interface NotesDao {

    // —— 时间点书签 ——

    @Query("SELECT * FROM episode_bookmarks WHERE episode_id = :episodeId"
            + " ORDER BY position_ms ASC, id ASC")
    LiveData<List<BookmarkEntity>> observeBookmarks(long episodeId);

    @Insert
    long insertBookmark(BookmarkEntity entity);

    @Query("UPDATE episode_bookmarks SET title = :title, note = :note, updated_at = :updatedAt"
            + " WHERE id = :bookmarkId")
    void updateBookmark(long bookmarkId, String title, String note, long updatedAt);

    @Query("DELETE FROM episode_bookmarks WHERE id = :bookmarkId")
    void deleteBookmark(long bookmarkId);

    // —— 听后笔记 ——

    @Query("SELECT * FROM episode_notes WHERE episode_id = :episodeId")
    LiveData<EpisodeNoteEntity> observeNote(long episodeId);

    @Query("SELECT * FROM episode_notes WHERE episode_id = :episodeId")
    EpisodeNoteEntity findNote(long episodeId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertNote(EpisodeNoteEntity entity);

    // —— 标签管理 ——

    @Query("SELECT * FROM tags ORDER BY created_at ASC, id ASC")
    LiveData<List<TagEntity>> observeAllTags();

    @Query("SELECT * FROM tags ORDER BY created_at ASC, id ASC")
    List<TagEntity> getAllTags();

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    TagEntity findTagByName(String name);

    @Query("SELECT * FROM tags WHERE id = :tagId LIMIT 1")
    TagEntity findTagById(long tagId);

    @Insert
    long insertTag(TagEntity entity);

    @Query("UPDATE tags SET name = :name WHERE id = :tagId")
    void renameTag(long tagId, String name);

    @Query("DELETE FROM tags WHERE id = :tagId")
    void deleteTag(long tagId);

    @Query("SELECT t.* FROM tags t INNER JOIN note_tags nt ON nt.tag_id = t.id"
            + " WHERE nt.episode_id = :episodeId ORDER BY t.created_at ASC, t.id ASC")
    LiveData<List<TagEntity>> observeTagsForNote(long episodeId);

    @Query("SELECT t.* FROM tags t INNER JOIN episode_tags et ON et.tag_id = t.id"
            + " WHERE et.episode_id = :episodeId ORDER BY t.created_at ASC, t.id ASC")
    LiveData<List<TagEntity>> observeTagsForEpisode(long episodeId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertNoteTag(NoteTagEntity entity);

    @Query("DELETE FROM note_tags WHERE episode_id = :episodeId AND tag_id = :tagId")
    void deleteNoteTag(long episodeId, long tagId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertEpisodeTag(EpisodeTagEntity entity);

    @Query("DELETE FROM episode_tags WHERE episode_id = :episodeId AND tag_id = :tagId")
    void deleteEpisodeTag(long episodeId, long tagId);

    // —— 精彩片段剪藏 ——

    @Query("SELECT * FROM clips WHERE episode_id = :episodeId"
            + " ORDER BY start_ms ASC, id ASC")
    LiveData<List<ClipEntity>> observeClips(long episodeId);

    @Insert
    long insertClip(ClipEntity entity);

    @Query("UPDATE clips SET start_ms = :startMs, end_ms = :endMs, title = :title,"
            + " note = :note, updated_at = :updatedAt WHERE id = :clipId")
    void updateClip(long clipId, long startMs, long endMs, String title, String note,
                    long updatedAt);

    @Query("DELETE FROM clips WHERE id = :clipId")
    void deleteClip(long clipId);

    // —— 图片附件 ——

    @Query("SELECT * FROM note_images WHERE episode_id = :episodeId"
            + " ORDER BY created_at ASC, id ASC")
    LiveData<List<NoteImageEntity>> observeImages(long episodeId);

    @Query("SELECT * FROM note_images WHERE id = :imageId LIMIT 1")
    NoteImageEntity findImageById(long imageId);

    @Insert
    long insertImage(NoteImageEntity entity);

    @Query("DELETE FROM note_images WHERE id = :imageId")
    void deleteImage(long imageId);

    // —— 笔记关联 ——

    @Query("SELECT r.id AS id,"
            + " CASE WHEN r.from_episode_id = :episodeId THEN r.to_episode_id"
            + " ELSE r.from_episode_id END AS episode_id,"
            + " CASE WHEN r.from_episode_id = :episodeId THEN r.to_episode_id"
            + " ELSE r.from_episode_id END AS related_episode_id,"
            + " e.title AS related_title, r.note AS note, r.created_at AS created_at"
            + " FROM episode_relations r"
            + " JOIN episodes e ON e.id = CASE WHEN r.from_episode_id = :episodeId"
            + " THEN r.to_episode_id ELSE r.from_episode_id END"
            + " WHERE r.from_episode_id = :episodeId OR r.to_episode_id = :episodeId"
            + " ORDER BY r.created_at DESC, r.id DESC")
    LiveData<List<RelationRow>> observeRelations(long episodeId);

    @Query("SELECT * FROM episode_relations WHERE"
            + " (from_episode_id = :first AND to_episode_id = :second)"
            + " OR (from_episode_id = :second AND to_episode_id = :first) LIMIT 1")
    EpisodeRelationEntity findRelationBetween(long first, long second);

    @Insert
    long insertRelation(EpisodeRelationEntity entity);

    @Query("DELETE FROM episode_relations WHERE id = :relationId")
    void deleteRelation(long relationId);
}
