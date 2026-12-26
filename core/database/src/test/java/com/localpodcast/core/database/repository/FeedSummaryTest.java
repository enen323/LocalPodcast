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
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.entity.QueueItemEntity;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.FeedSummary;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/**
 * 订阅首页统计与取消订阅级联清理单测。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedSummaryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SubscriptionRepository repository;
    private SerialWriteQueue writeQueue;
    private long feedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        repository = new SubscriptionRepository(database, null, null, writeQueue, () -> 1_000L);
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
    public void unreadCountIgnoresCompletedEpisodes() throws Exception {
        long first = insertEpisode("ep-1", 1_000L);
        long second = insertEpisode("ep-2", 2_000L);
        long third = insertEpisode("ep-3", 3_000L);
        insertProgress(third, 9_000L, true);

        List<FeedSummary> summaries = LiveDataTestSupport.awaitValue(repository.observeFeedSummaries());

        assertNotNull(summaries);
        assertEquals(1, summaries.size());
        assertEquals(2, summaries.get(0).getUnreadCount());
        assertTrue(summaries.get(0).hasUnread());
        assertEquals(Long.valueOf(3_000L), summaries.get(0).getLatestEpisodeAt());
        assertEquals(first, database.episodeDao().findById(first).id);
        assertEquals(second, database.episodeDao().findById(second).id);
    }

    @Test
    public void episodeIdsOfFeedAreListed() {
        insertEpisode("ep-1", 1_000L);
        insertEpisode("ep-2", 2_000L);

        List<Long> ids = repository.getEpisodeIds(feedId);

        assertEquals(2, ids.size());
    }

    @Test
    public void unsubscribeRemovesFeedEpisodesProgressQueueAndDownloadRecords() {
        long episodeId = insertEpisode("ep-1", 1_000L);

        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        database.playbackProgressDao().upsert(progress);

        QueueItemEntity queueItem = new QueueItemEntity();
        queueItem.episodeId = episodeId;
        queueItem.position = 0;
        database.queueDao().insert(queueItem);

        DownloadTaskEntity downloadTask = new DownloadTaskEntity();
        downloadTask.episodeId = episodeId;
        downloadTask.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(downloadTask);

        boolean removed = repository.unsubscribe(feedId);

        assertTrue(removed);
        assertNull(database.feedDao().findById(feedId));
        assertEquals(0, database.episodeDao().getByFeed(feedId).size());
        assertNull(database.playbackProgressDao().findByEpisode(episodeId));
        assertNull(database.queueDao().findByEpisode(episodeId));
        assertNull(database.downloadTaskDao().findByEpisode(episodeId));
    }

    @Test
    public void unsubscribeDeletesDownloadedFiles() throws IOException {
        long episodeId = insertEpisode("ep-1", 1_000L);
        File downloaded = Files.createTempFile("podcast-", ".mp3").toFile();
        downloaded.deleteOnExit();

        DownloadTaskEntity downloadTask = new DownloadTaskEntity();
        downloadTask.episodeId = episodeId;
        downloadTask.state = DownloadState.COMPLETED;
        downloadTask.localPath = downloaded.getAbsolutePath();
        database.downloadTaskDao().upsert(downloadTask);

        boolean removed = repository.unsubscribe(feedId);

        assertTrue(removed);
        assertFalse("下载目录不残留该订阅文件", downloaded.exists());
    }

    private long insertEpisode(String title, long publishedAt) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + title;
        episode.title = title;
        episode.publishedAt = publishedAt;
        episode.inFeed = true;
        long id = database.episodeDao().insert(episode);
        episode.id = id;
        return id;
    }

    private void insertProgress(long episodeId, long positionMs, boolean completed) {
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        progress.positionMs = positionMs;
        progress.completed = completed;
        database.playbackProgressDao().upsert(progress);
    }
}
