package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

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

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 时间点书签仓库单测：增删查、排序、剧集隔离与级联删除。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BookmarkRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private BookmarkRepositoryImpl repository;
    private final AtomicLong clockMs = new AtomicLong(1_000L);
    private long episodeId;
    private long secondEpisodeId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        repository = new BookmarkRepositoryImpl(database.bookmarkDao(), new SerialWriteQueue(),
                clockMs::get);

        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        long feedId = database.feedDao().insert(feed);

        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-1";
        episode.title = "第一集";
        episodeId = database.episodeDao().insert(episode);

        EpisodeEntity second = new EpisodeEntity();
        second.feedId = feedId;
        second.guid = "guid-2";
        second.title = "第二集";
        secondEpisodeId = database.episodeDao().insert(second);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void addBookmarkStoresPositionNoteAndTimestamp() {
        long id = repository.addBookmark(episodeId, 30_000L, "关键观点");

        List<Bookmark> bookmarks = repository.getBookmarks(episodeId);
        assertEquals(1, bookmarks.size());
        Bookmark bookmark = bookmarks.get(0);
        assertEquals(id, bookmark.getId());
        assertEquals(episodeId, bookmark.getEpisodeId());
        assertEquals(30_000L, bookmark.getPositionMs());
        assertEquals("关键观点", bookmark.getNote());
        assertEquals(1_000L, bookmark.getCreatedAt());
    }

    @Test
    public void bookmarksAreSortedByPosition() {
        repository.addBookmark(episodeId, 50_000L, "后面");
        repository.addBookmark(episodeId, 10_000L, "前面");

        List<Bookmark> bookmarks = repository.getBookmarks(episodeId);

        assertEquals(2, bookmarks.size());
        assertEquals(10_000L, bookmarks.get(0).getPositionMs());
        assertEquals(50_000L, bookmarks.get(1).getPositionMs());
    }

    @Test
    public void bookmarksAreScopedToEpisode() {
        repository.addBookmark(episodeId, 10_000L, "第一集书签");
        repository.addBookmark(secondEpisodeId, 20_000L, "第二集书签");

        List<Bookmark> first = repository.getBookmarks(episodeId);
        List<Bookmark> second = repository.getBookmarks(secondEpisodeId);

        assertEquals(1, first.size());
        assertEquals("第一集书签", first.get(0).getNote());
        assertEquals(1, second.size());
        assertEquals("第二集书签", second.get(0).getNote());
    }

    @Test
    public void deleteBookmarkRemovesOnlyTarget() {
        long firstId = repository.addBookmark(episodeId, 10_000L, "保留");
        long secondId = repository.addBookmark(episodeId, 20_000L, "删除");

        repository.deleteBookmark(secondId);

        List<Bookmark> bookmarks = repository.getBookmarks(episodeId);
        assertEquals(1, bookmarks.size());
        assertEquals(firstId, bookmarks.get(0).getId());
    }

    @Test
    public void blankNoteAndNegativePositionAreNormalized() {
        repository.addBookmark(episodeId, -5L, null);

        Bookmark bookmark = repository.getBookmarks(episodeId).get(0);
        assertEquals(0L, bookmark.getPositionMs());
        assertEquals("", bookmark.getNote());
    }

    @Test
    public void observeBookmarksEmitsStoredList() throws InterruptedException {
        repository.addBookmark(episodeId, 15_000L, "观察我");

        List<Bookmark> value = LiveDataTestSupport.awaitValue(
                repository.observeBookmarks(episodeId));

        assertNotNull(value);
        assertEquals(1, value.size());
        assertEquals("观察我", value.get(0).getNote());
    }

    @Test
    public void deletingEpisodeCascadesBookmarks() {
        repository.addBookmark(episodeId, 15_000L, "随剧集删除");
        assertEquals(1, database.bookmarkDao().count());

        database.getOpenHelper().getWritableDatabase()
                .execSQL("DELETE FROM episodes WHERE id = " + episodeId);

        assertTrue(repository.getBookmarks(episodeId).isEmpty());
        assertEquals(0, database.bookmarkDao().count());
    }
}
