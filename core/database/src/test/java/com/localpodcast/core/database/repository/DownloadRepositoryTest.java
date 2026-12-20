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
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.DownloadCandidate;
import com.localpodcast.core.model.DownloadCleanupCandidate;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Collections;
import java.util.List;

/**
 * 下载任务仓库单测：状态读写、并发准入、排队顺序、配额统计与自动下载候选查询。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Rule
    public org.junit.rules.TemporaryFolder folder = new org.junit.rules.TemporaryFolder();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private long feedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        repository = new DownloadRepositoryImpl(database, writeQueue, () -> 1_000L);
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
    public void markingQueuedCreatesATask() {
        long episodeId = addEpisode("a");

        repository.markQueued(episodeId, 1_000L);

        DownloadTaskItem task = repository.findTask(episodeId);
        assertNotNull(task);
        assertEquals(DownloadState.QUEUED, task.getState());
        assertEquals(feedId, task.getFeedId());
    }

    @Test
    public void markingQueuedKeepsAttemptCountAndDownloadedBytes() {
        long episodeId = addEpisode("a");
        DownloadTaskEntity entity = new DownloadTaskEntity();
        entity.episodeId = episodeId;
        entity.state = DownloadState.FAILED;
        entity.attemptCount = 2;
        entity.bytesDownloaded = 500L;
        database.downloadTaskDao().upsert(entity);

        repository.markQueued(episodeId, 2_000L);

        DownloadTaskItem task = repository.findTask(episodeId);
        assertEquals(DownloadState.QUEUED, task.getState());
        assertEquals(2, task.getAttemptCount());
        assertEquals(500L, task.getBytesDownloaded());
    }

    @Test
    public void markingQueuedDoesNotOverrideCompletedTask() {
        long episodeId = addEpisode("a");
        DownloadTaskEntity entity = new DownloadTaskEntity();
        entity.episodeId = episodeId;
        entity.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(entity);

        repository.markQueued(episodeId, 2_000L);

        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
    }

    @Test
    public void admissionFollowsFifoOrder() {
        long first = addEpisode("a");
        long second = addEpisode("b");
        repository.markQueued(first, 1_000L);
        repository.markQueued(second, 2_000L);

        assertFalse("非队首任务不能先开始", repository.tryAdmit(second, 2, 3_000L));
        assertTrue(repository.tryAdmit(first, 2, 3_000L));
        assertEquals(DownloadState.DOWNLOADING, repository.findState(first));
        assertEquals(DownloadState.QUEUED, repository.findState(second));
    }

    @Test
    public void admissionIsDeniedWhenSlotsAreFull() {
        long first = addEpisode("a");
        long second = addEpisode("b");
        long third = addEpisode("c");
        repository.markQueued(first, 1_000L);
        repository.markQueued(second, 2_000L);
        repository.markQueued(third, 3_000L);

        assertTrue(repository.tryAdmit(first, 2, 4_000L));
        assertTrue(repository.tryAdmit(second, 2, 4_000L));
        assertFalse(repository.tryAdmit(third, 2, 4_000L));
        assertEquals(DownloadState.QUEUED, repository.findState(third));
    }

    @Test
    public void queuedEpisodeIdsAreOrderedByEnqueueTime() {
        long first = addEpisode("a");
        long second = addEpisode("b");
        repository.markQueued(second, 2_000L);
        repository.markQueued(first, 1_000L);

        List<Long> queued = repository.findQueuedEpisodeIds();

        assertEquals(2, queued.size());
        assertEquals(Long.valueOf(first), queued.get(0));
        assertEquals(Long.valueOf(second), queued.get(1));
        assertEquals(Long.valueOf(first), repository.findOldestQueuedEpisodeId());
    }

    @Test
    public void attemptCountCanBeIncrementedAndReset() {
        long episodeId = addEpisode("a");
        repository.markQueued(episodeId, 1_000L);

        assertEquals(1, repository.incrementAttempt(episodeId, 2_000L));
        assertEquals(2, repository.incrementAttempt(episodeId, 3_000L));

        repository.resetAttempt(episodeId, 4_000L);

        assertEquals(0, repository.findTask(episodeId).getAttemptCount());
    }

    @Test
    public void usedSpaceIsSummedFromRealFiles() throws IOException {
        long first = addEpisode("a");
        long second = addEpisode("b");
        File firstFile = folder.newFile("first.mp3");
        File secondFile = folder.newFile("second.mp3");
        createFile(firstFile, 120L);
        createFile(secondFile, 80L);
        repository.markQueued(first, 500L);
        repository.markQueued(second, 500L);
        repository.markCompleted(first, firstFile.getAbsolutePath(), 120L, null, null, 1_000L);
        repository.markCompleted(second, secondFile.getAbsolutePath(), 80L, null, null, 1_000L);

        assertEquals(200L, repository.getUsedBytes());
    }

    @Test
    public void autoDownloadCandidatesOnlyIncludeNewUndownloadedAudioEpisodes() {
        long recent = addEpisode("recent", 9_000L, 9_000L);
        long old = addEpisode("old", 500L, 500L);
        long downloaded = addEpisode("downloaded", 9_000L, 9_000L);
        DownloadTaskEntity entity = new DownloadTaskEntity();
        entity.episodeId = downloaded;
        entity.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(entity);

        List<DownloadCandidate> candidates = repository.findAutoDownloadCandidates(feedId, 1_000L);

        assertEquals(1, candidates.size());
        assertEquals(recent, candidates.get(0).getEpisodeId());
        assertFalse(candidates.get(0).isVideo());
        assertNotNull(old);
    }

    @Test
    public void downloadableEpisodeIdsExcludeCompletedAndVideoEpisodes() {
        long audio = addEpisode("audio", 9_000L, 9_000L);
        long video = addEpisode("video", 9_000L, 9_000L);
        EpisodeEntity videoEntity = database.episodeDao().findById(video);
        videoEntity.mediaKind = com.localpodcast.core.model.MediaKind.VIDEO;
        database.episodeDao().update(videoEntity);

        List<Long> ids = repository.findEpisodeIdsToDownload(feedId);

        assertEquals(1, ids.size());
        assertEquals(Long.valueOf(audio), ids.get(0));
    }

    @Test
    public void cleanupCandidatesCarryPlaybackAndFavoriteInformation() {
        long episodeId = addEpisode("a", 9_000L, 9_000L);
        DownloadTaskEntity entity = new DownloadTaskEntity();
        entity.episodeId = episodeId;
        entity.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(entity);
        com.localpodcast.core.database.entity.PlaybackProgressEntity progress =
                new com.localpodcast.core.database.entity.PlaybackProgressEntity();
        progress.episodeId = episodeId;
        progress.completed = true;
        progress.lastPlayedAt = 500L;
        database.playbackProgressDao().upsert(progress);

        List<DownloadCleanupCandidate> candidates = repository.findCleanupCandidates();

        assertEquals(1, candidates.size());
        assertTrue(candidates.get(0).isCompleted());
        assertEquals(Long.valueOf(500L), candidates.get(0).getLastPlayedAt());
        assertFalse(candidates.get(0).isFavorite());
    }

    @Test
    public void localFilePathIsOnlyReturnedWhenFileExists() throws IOException {
        long episodeId = addEpisode("a");
        DownloadTaskEntity entity = new DownloadTaskEntity();
        entity.episodeId = episodeId;
        entity.state = DownloadState.COMPLETED;
        entity.localPath = "/tmp/local-podcast-missing-" + episodeId + ".mp3";
        database.downloadTaskDao().upsert(entity);

        assertNull(repository.findLocalFilePath(episodeId));
    }

    private long addEpisode(String guid) {
        return addEpisode(guid, 9_000L, 9_000L);
    }

    private long addEpisode(String guid, long publishedAt, long addedAt) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = guid;
        episode.title = guid;
        episode.enclosureUrl = "https://example.com/" + guid + ".mp3";
        episode.mimeType = "audio/mpeg";
        episode.publishedAt = publishedAt;
        episode.addedAt = addedAt;
        episode.updatedAt = addedAt;
        return database.episodeDao().insert(episode);
    }

    private static void createFile(File file, long size) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.setLength(size);
        }
    }
}
