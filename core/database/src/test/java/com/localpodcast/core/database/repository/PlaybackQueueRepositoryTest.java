package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.QueueEntry;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 播放队列仓库单测：队列持久化、排序、移除与恢复。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackQueueRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private PlaybackQueueRepositoryImpl repository;
    private long feedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        WriteQueue writeQueue = new SerialWriteQueue();
        repository = new PlaybackQueueRepositoryImpl(database.queueDao(), writeQueue, () -> 1_000L);

        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        feed.title = "示例订阅";
        feedId = database.feedDao().insert(feed);
        insertEpisode(1L);
        insertEpisode(2L);
        insertEpisode(3L);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void replacingTheQueueKeepsOnlyTheGivenEpisode() {
        repository.replaceQueue(1L);

        List<QueueEntry> queue = repository.getQueue();

        assertEquals(1, queue.size());
        assertEquals(1L, queue.get(0).getEpisodeId());
        assertEquals(0, queue.get(0).getPosition());
    }

    @Test
    public void appendingAddsTheEpisodeAtTheEnd() {
        repository.replaceQueue(1L);

        repository.appendToQueue(2L);

        List<QueueEntry> queue = repository.getQueue();
        assertEquals(2, queue.size());
        assertEquals(2L, queue.get(1).getEpisodeId());
        assertEquals(1, queue.get(1).getPosition());
    }

    @Test
    public void appendingTwiceDoesNotDuplicateTheEpisode() {
        repository.replaceQueue(1L);

        repository.appendToQueue(2L);
        repository.appendToQueue(2L);

        assertEquals(2, repository.getQueue().size());
    }

    @Test
    public void insertNextPutsTheEpisodeAfterTheCurrentOne() {
        repository.replaceQueue(1L);
        repository.appendToQueue(3L);

        repository.insertNext(2L, 1L);

        List<QueueEntry> queue = repository.getQueue();
        assertEquals(3, queue.size());
        assertEquals(1L, queue.get(0).getEpisodeId());
        assertEquals(2L, queue.get(1).getEpisodeId());
        assertEquals(3L, queue.get(2).getEpisodeId());
        assertEquals(0, queue.get(0).getPosition());
        assertEquals(1, queue.get(1).getPosition());
        assertEquals(2, queue.get(2).getPosition());
    }

    @Test
    public void insertNextWithoutACurrentEpisodeInsertsAtTheHead() {
        repository.appendToQueue(2L);

        repository.insertNext(1L, 999L);

        assertEquals(1L, repository.getQueue().get(0).getEpisodeId());
    }

    @Test
    public void insertNextMovesAnAlreadyQueuedEpisode() {
        repository.replaceQueue(1L);
        repository.appendToQueue(2L);

        repository.insertNext(2L, 1L);

        List<QueueEntry> queue = repository.getQueue();
        assertEquals(2, queue.size());
        assertEquals(2L, queue.get(1).getEpisodeId());
    }

    @Test
    public void removingAnEpisodeRenumbersTheRemainingItems() {
        repository.replaceQueue(1L);
        repository.appendToQueue(2L);
        repository.appendToQueue(3L);

        repository.removeFromQueue(2L);

        List<QueueEntry> queue = repository.getQueue();
        assertEquals(2, queue.size());
        assertEquals(0, queue.get(0).getPosition());
        assertEquals(1, queue.get(1).getPosition());
    }

    @Test
    public void movingAnItemReordersTheQueue() {
        repository.replaceQueue(1L);
        repository.appendToQueue(2L);
        repository.appendToQueue(3L);

        repository.moveInQueue(0, 2);

        List<QueueEntry> queue = repository.getQueue();
        assertEquals(2L, queue.get(0).getEpisodeId());
        assertEquals(3L, queue.get(1).getEpisodeId());
        assertEquals(1L, queue.get(2).getEpisodeId());
    }

    @Test
    public void movingOutOfRangeIsIgnored() {
        repository.replaceQueue(1L);

        repository.moveInQueue(5, 0);

        assertEquals(1, repository.getQueue().size());
    }

    @Test
    public void clearingRemovesEveryItem() {
        repository.replaceQueue(1L);
        repository.appendToQueue(2L);

        repository.clearQueue();

        assertTrue(repository.getQueue().isEmpty());
    }

    @Test
    public void queueSurvivesARepositoryRestart() {
        repository.replaceQueue(1L);
        repository.appendToQueue(2L);

        PlaybackQueueRepositoryImpl reopened =
                new PlaybackQueueRepositoryImpl(database.queueDao(), new SerialWriteQueue(),
                        () -> 2_000L);

        List<QueueEntry> queue = reopened.getQueue();
        assertEquals(2, queue.size());
        assertEquals(1L, queue.get(0).getEpisodeId());
        assertEquals(2L, queue.get(1).getEpisodeId());
    }

    @Test
    public void queueEntriesCarryTheEpisodeTitleAndFeedTitle() {
        repository.replaceQueue(1L);

        QueueEntry entry = repository.getQueue().get(0);

        assertEquals("剧集 1", entry.getTitle());
        assertEquals("示例订阅", entry.getFeedTitle());
    }

    private void insertEpisode(long episodeId) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + episodeId;
        episode.title = "剧集 " + episodeId;
        episode.durationMs = 60_000L;
        database.episodeDao().insert(episode);
    }
}
