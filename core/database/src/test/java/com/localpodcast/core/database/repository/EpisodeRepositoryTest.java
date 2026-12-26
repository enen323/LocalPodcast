package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.PlaybackProgress;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 剧集仓库与 DAO 单测：分页排序、收藏、进度与统计查询（DB-04）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private EpisodeRepositoryImpl repository;
    private SerialWriteQueue writeQueue;
    private long feedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        repository = new EpisodeRepositoryImpl(database, writeQueue, () -> 5_000L);
        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        feed.title = "示例播客";
        feedId = database.feedDao().insert(feed);
    }

    @After
    public void tearDown() {
        writeQueue.shutdown();
        database.close();
    }

    @Test
    public void episodesAreOrderedByPublishedAtDescThenIdDesc() throws Exception {
        insertEpisode("older", 1_000L);
        insertEpisode("newer", 3_000L);
        insertEpisode("same", 2_000L);

        List<Episode> episodes = LiveDataTestSupport.awaitValue(repository.observeEpisodes(feedId, 20, 0));

        assertNotNull(episodes);
        assertEquals(3, episodes.size());
        assertEquals("newer", episodes.get(0).title);
        assertEquals("same", episodes.get(1).title);
        assertEquals("older", episodes.get(2).title);
    }

    @Test
    public void paginationReturnsRequestedWindow() throws Exception {
        for (int i = 0; i < 25; i++) {
            insertEpisode("ep-" + i, 1_000L + i);
        }

        List<Episode> firstPage = LiveDataTestSupport.awaitValue(repository.observeEpisodes(feedId, 20, 0));
        List<Episode> secondPage = LiveDataTestSupport.awaitValue(repository.observeEpisodes(feedId, 20, 20));

        assertEquals(20, firstPage.size());
        assertEquals(5, secondPage.size());
        assertEquals("ep-24", firstPage.get(0).title);
        assertEquals("ep-4", secondPage.get(0).title);
    }

    @Test
    public void favoriteFlagIsPersisted() throws Exception {
        EpisodeEntity episode = insertEpisode("ep-1", 1_000L);

        repository.setFavorite(episode.id, true);

        assertTrue(database.episodeDao().findById(episode.id).favorite);
        List<Episode> favorites = LiveDataTestSupport.awaitValue(repository.observeFavorites());
        assertEquals(1, favorites.size());

        repository.setFavorite(episode.id, false);
        assertFalse(database.episodeDao().findById(episode.id).favorite);
    }

    @Test
    public void progressAndCompletedStateArePersisted() throws Exception {
        EpisodeEntity episode = insertEpisode("ep-1", 1_000L);

        repository.saveProgress(episode.id, 95_000L, 100_000L, true);

        PlaybackProgress progress = repository.findProgress(episode.id);
        assertNotNull(progress);
        assertEquals(95_000L, progress.positionMs);
        assertTrue(progress.completed);
        assertEquals(Long.valueOf(5_000L), progress.lastPlayedAt);
    }

    @Test
    public void searchMatchesTitleAndFeedTitle() throws Exception {
        insertEpisode("中文标题", 1_000L);

        List<Episode> byTitle = LiveDataTestSupport.awaitValue(repository.search("中文", 20, 0));
        assertEquals(1, byTitle.size());

        List<Episode> byFeedTitle = LiveDataTestSupport.awaitValue(repository.search("示例", 20, 0));
        assertEquals(1, byFeedTitle.size());
    }

    @Test
    public void searchEscapesWildcardCharacters() throws Exception {
        insertEpisode("100% 纯度", 1_000L);

        List<Episode> result = LiveDataTestSupport.awaitValue(repository.search("%", 20, 0));

        assertEquals(1, result.size());
    }

    @Test
    public void missingEpisodeReturnsNull() {
        assertNull(repository.findEpisodeById(999L));
    }

    private EpisodeEntity insertEpisode(String title, long publishedAt) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + title + "-" + publishedAt;
        episode.title = title;
        episode.publishedAt = publishedAt;
        episode.inFeed = true;
        long id = database.episodeDao().insert(episode);
        episode.id = id;
        return episode;
    }
}
