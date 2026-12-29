package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.LiveDataTestSupport;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.Bookmark;
import com.localpodcast.core.model.Clip;
import com.localpodcast.core.model.EpisodeNote;
import com.localpodcast.core.model.EpisodeRelation;
import com.localpodcast.core.model.Tag;
import com.localpodcast.core.model.repository.NotesRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 笔记仓储单测：书签、笔记、标签、片段剪藏、图片附件与节目关联。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NotesRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private NotesRepository repository;
    private long episodeId;
    private long otherEpisodeId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        repository = new NotesRepositoryImpl(database, writeQueue, () -> 1_000L);
        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        feed.title = "示例播客";
        long feedId = database.feedDao().insert(feed);
        episodeId = insertEpisode(feedId, "第一期");
        otherEpisodeId = insertEpisode(feedId, "第二期");
    }

    @After
    public void tearDown() {
        writeQueue.shutdown();
        database.close();
    }

    private long insertEpisode(long feedId, String title) {
        EpisodeEntity entity = new EpisodeEntity();
        entity.guid = title;
        entity.feedId = feedId;
        entity.title = title;
        return database.episodeDao().insert(entity);
    }

    @Test
    public void bookmarksAreOrderedAndEditable() throws Exception {
        long later = repository.addBookmark(episodeId, 30_000L, "后", "备注B");
        long earlier = repository.addBookmark(episodeId, -100L, "前", "备注A");
        assertTrue(later > 0L && earlier > 0L);

        List<Bookmark> bookmarks = LiveDataTestSupport.awaitValue(
                repository.observeBookmarks(episodeId));
        assertEquals(2, bookmarks.size());
        assertEquals(0L, bookmarks.get(0).getPositionMs());
        assertEquals("前", bookmarks.get(0).getTitle());

        repository.updateBookmark(earlier, "已更新", "新备注");
        bookmarks = LiveDataTestSupport.awaitValue(repository.observeBookmarks(episodeId));
        assertEquals("已更新", bookmarks.get(0).getTitle());
        assertEquals("新备注", bookmarks.get(0).getNote());

        repository.deleteBookmark(later);
        bookmarks = LiveDataTestSupport.awaitValue(repository.observeBookmarks(episodeId));
        assertEquals(1, bookmarks.size());
    }

    @Test
    public void noteIsIndependentPerEpisode() throws Exception {
        repository.saveNote(episodeId, "第一期笔记");
        repository.saveNote(otherEpisodeId, "第二期笔记");

        EpisodeNote first = LiveDataTestSupport.awaitValue(repository.observeNote(episodeId));
        EpisodeNote second = LiveDataTestSupport.awaitValue(repository.observeNote(otherEpisodeId));
        assertEquals("第一期笔记", first.getContent());
        assertEquals("第二期笔记", second.getContent());

        repository.saveNote(episodeId, "修改后的笔记");
        assertEquals("修改后的笔记", repository.findNote(episodeId).getContent());
    }

    @Test
    public void tagsCanBeManagedAndAssignedToNoteAndEpisode() throws Exception {
        long tagId = repository.createTag(" 重点 ", "#FF0000");
        try {
            repository.createTag("重点", "");
            fail("重复标签应抛出异常");
        } catch (IllegalArgumentException expected) {
            // 期望
        }
        repository.assignTagToNote(episodeId, tagId);
        repository.assignTagToEpisode(episodeId, tagId);

        List<Tag> noteTags = LiveDataTestSupport.awaitValue(
                repository.observeTagsForNote(episodeId));
        List<Tag> episodeTags = LiveDataTestSupport.awaitValue(
                repository.observeTagsForEpisode(episodeId));
        assertEquals(1, noteTags.size());
        assertEquals("重点", noteTags.get(0).getName());
        assertEquals(1, episodeTags.size());

        repository.renameTag(tagId, "必听");
        assertEquals("必听", repository.observeAllTags().getValue() == null
                ? LiveDataTestSupport.awaitValue(repository.observeAllTags()).get(0).getName()
                : repository.observeAllTags().getValue().get(0).getName());

        repository.deleteTag(tagId);
        assertTrue(LiveDataTestSupport.awaitValue(
                repository.observeTagsForNote(episodeId)).isEmpty());
        assertTrue(LiveDataTestSupport.awaitValue(
                repository.observeTagsForEpisode(episodeId)).isEmpty());
    }

    @Test
    public void clipsValidateRangeAndPersist() throws Exception {
        try {
            repository.addClip(episodeId, 5_000L, 5_000L, "非法", "");
            fail("结束时间不大于开始时间应抛出异常");
        } catch (IllegalArgumentException expected) {
            // 期望
        }
        long id = repository.addClip(episodeId, 1_000L, 8_000L, "金句", "值得回听");
        List<Clip> clips = LiveDataTestSupport.awaitValue(repository.observeClips(episodeId));
        assertEquals(1, clips.size());
        assertEquals(1_000L, clips.get(0).getStartMs());
        assertEquals(8_000L, clips.get(0).getEndMs());
        assertEquals(7_000L, clips.get(0).getDurationMs());

        repository.updateClip(id, 2_000L, 9_000L, "金句2", "备注");
        clips = LiveDataTestSupport.awaitValue(repository.observeClips(episodeId));
        assertEquals(2_000L, clips.get(0).getStartMs());
        assertEquals("金句2", clips.get(0).getTitle());

        repository.deleteClip(id);
        assertTrue(LiveDataTestSupport.awaitValue(repository.observeClips(episodeId)).isEmpty());
    }

    @Test
    public void imageAttachmentRecordsPathAndReturnsPathOnDelete() throws Exception {
        long id = repository.addImage(episodeId, "/data/note_images/a.jpg", "image/jpeg", 128L);
        assertEquals(1, LiveDataTestSupport.awaitValue(
                repository.observeImages(episodeId)).size());
        String path = repository.deleteImage(id);
        assertEquals("/data/note_images/a.jpg", path);
        assertTrue(LiveDataTestSupport.awaitValue(repository.observeImages(episodeId)).isEmpty());
    }

    @Test
    public void relationsRejectSelfAndDuplicateAndShowBothDirections() throws Exception {
        try {
            repository.addRelation(episodeId, episodeId, "自关联");
            fail("自关联应被拒绝");
        } catch (IllegalArgumentException expected) {
            // 期望
        }
        long relationId = repository.addRelation(episodeId, otherEpisodeId, "同一主题");
        try {
            repository.addRelation(otherEpisodeId, episodeId, "反向重复");
            fail("重复关联应被拒绝");
        } catch (IllegalArgumentException expected) {
            // 期望
        }
        List<EpisodeRelation> relations = LiveDataTestSupport.awaitValue(
                repository.observeRelations(episodeId));
        assertEquals(1, relations.size());
        assertEquals(otherEpisodeId, relations.get(0).getRelatedEpisodeId());
        assertEquals("第二期", relations.get(0).getRelatedEpisodeTitle());
        assertEquals("同一主题", relations.get(0).getNote());

        List<EpisodeRelation> reverse = LiveDataTestSupport.awaitValue(
                repository.observeRelations(otherEpisodeId));
        assertEquals(1, reverse.size());
        assertEquals(episodeId, reverse.get(0).getRelatedEpisodeId());

        repository.deleteRelation(relationId);
        assertTrue(LiveDataTestSupport.awaitValue(
                repository.observeRelations(episodeId)).isEmpty());
    }
}
