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
import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.PlaybackProgress;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 播放进度仓库单测：进度写入、完成标记保持与最近播放查询。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackProgressRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private PlaybackProgressRepositoryImpl repository;
    private long feedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        WriteQueue writeQueue = new SerialWriteQueue();
        repository = new PlaybackProgressRepositoryImpl(database.playbackProgressDao(), writeQueue,
                () -> 1_000L);

        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        feedId = database.feedDao().insert(feed);
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-1";
        episode.title = "剧集";
        database.episodeDao().insert(episode);
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void progressIsStoredAndReadBack() {
        repository.save(1L, 30_000L, 60_000L, false);

        PlaybackProgress progress = repository.findProgress(1L);

        assertNotNull(progress);
        assertEquals(30_000L, progress.positionMs);
        assertEquals(60_000L, progress.durationMs);
        assertFalse(progress.completed);
    }

    @Test
    public void missingProgressReturnsNull() {
        assertNull(repository.findProgress(999L));
    }

    @Test
    public void completedFlagIsKeptOnLaterSaves() {
        repository.save(1L, 60_000L, 60_000L, true);

        repository.save(1L, 1_000L, 60_000L, false);

        assertTrue(repository.findProgress(1L).completed);
    }

    @Test
    public void markingCompletedSetsTheFlag() {
        repository.save(1L, 10_000L, 60_000L, false);

        repository.markCompleted(1L, 60_000L);

        assertTrue(repository.findProgress(1L).completed);
    }

    @Test
    public void resettingRemovesTheProgress() {
        repository.save(1L, 10_000L, 60_000L, true);

        repository.reset(1L);

        assertNull(repository.findProgress(1L));
    }

    @Test
    public void mostRecentlyPlayedIsReturned() {
        repository.save(1L, 10_000L, 60_000L, false);

        PlaybackProgress latest = repository.findMostRecentlyPlayed();

        assertNotNull(latest);
        assertEquals(1L, latest.episodeId);
    }

    @Test
    public void mostRecentlyPlayedIsNullWithoutHistory() {
        assertNull(repository.findMostRecentlyPlayed());
    }

    @Test
    public void progressSurvivesARepositoryRestart() {
        repository.save(1L, 25_000L, 60_000L, false);

        PlaybackProgressRepositoryImpl reopened =
                new PlaybackProgressRepositoryImpl(database.playbackProgressDao(),
                        new SerialWriteQueue(), () -> 2_000L);

        assertEquals(25_000L, reopened.findProgress(1L).positionMs);
    }
}
