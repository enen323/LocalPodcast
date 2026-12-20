package com.localpodcast.core.download;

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
import com.localpodcast.core.database.repository.DownloadRepositoryImpl;
import com.localpodcast.core.model.DownloadState;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * 下载服务单测（DL-01、DL-04、DL-11）：入队、暂停/继续/取消/删除、重试与播放中删除保护。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadServiceImplTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private DownloadFileStore fileStore;
    private DownloadTestSupport.FixedClock clock;
    private DownloadTestSupport.FakeDownloadSettingsRepository settings;
    private DownloadTestSupport.FakeDownloadGuard guard;
    private DownloadServiceImpl service;
    private long feedId;

    @Before
    public void setUp() throws IOException {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        clock = new DownloadTestSupport.FixedClock(6_000_000L);
        repository = new DownloadRepositoryImpl(database, writeQueue, clock);
        fileStore = new DownloadFileStore(folder.newFolder("downloads"));
        settings = new DownloadTestSupport.FakeDownloadSettingsRepository();
        guard = new DownloadTestSupport.FakeDownloadGuard();
        DownloadQuotaManager quotaManager = new DownloadQuotaManager(repository, fileStore, guard, clock);
        // 调度器不连接 WorkManager：只验证状态与文件行为。
        service = new DownloadServiceImpl(repository, new DownloadScheduler(() -> null), fileStore,
                quotaManager, settings, new DownloadTestSupport.FakeEpisodeRepository(), guard, clock);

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
    public void enqueueMarksTaskAsQueued() {
        long episodeId = addEpisode("a");

        service.enqueue(episodeId);

        assertEquals(DownloadState.QUEUED, repository.findState(episodeId));
    }

    @Test
    public void enqueueDoesNotDuplicateCompletedTask() {
        long episodeId = addEpisode("a");
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(task);

        service.enqueue(episodeId);

        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
    }

    @Test
    public void enqueueAllQueuesEveryUndownloadedEpisode() {
        long first = addEpisode("a");
        long second = addEpisode("b");
        long completed = addEpisode("c");
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = completed;
        task.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(task);

        service.enqueueAll(feedId);

        assertEquals(DownloadState.QUEUED, repository.findState(first));
        assertEquals(DownloadState.QUEUED, repository.findState(second));
        assertEquals(DownloadState.COMPLETED, repository.findState(completed));
    }

    @Test
    public void pauseKeepsPartFileAndSetsPausedState() throws IOException {
        long episodeId = addEpisode("a");
        File part = fileStore.partFile(fileStore.finalFile(episodeId, "audio/mpeg", null));
        writeBytes(part, 100L);
        repository.markQueued(episodeId, clock.nowMillis());

        service.pause(episodeId);

        assertEquals(DownloadState.PAUSED, repository.findState(episodeId));
        assertTrue("暂停应保留分片文件", part.exists());
        assertEquals(100L, part.length());
    }

    @Test
    public void resumeMovesTaskBackToQueued() {
        long episodeId = addEpisode("a");
        repository.markQueued(episodeId, clock.nowMillis());
        service.pause(episodeId);

        service.resume(episodeId);

        assertEquals(DownloadState.QUEUED, repository.findState(episodeId));
    }

    @Test
    public void cancelRemovesTaskAndPartFile() throws IOException {
        long episodeId = addEpisode("a");
        File part = fileStore.partFile(fileStore.finalFile(episodeId, "audio/mpeg", null));
        writeBytes(part, 100L);
        repository.markQueued(episodeId, clock.nowMillis());

        service.cancel(episodeId);

        assertNull(repository.findTask(episodeId));
        assertFalse(part.exists());
    }

    @Test
    public void deleteCompletedDownloadRemovesFileAndRecord() throws IOException {
        long episodeId = addEpisode("a");
        File finalFile = fileStore.finalFile(episodeId, "audio/mpeg", null);
        writeBytes(finalFile, 200L);
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        task.localPath = finalFile.getAbsolutePath();
        database.downloadTaskDao().upsert(task);

        service.deleteDownload(episodeId);

        assertNull(repository.findTask(episodeId));
        assertFalse(finalFile.exists());
        assertTrue(guard.getRemoved().isEmpty());
    }

    @Test
    public void deletingCurrentlyPlayingDownloadNotifiesPlaybackGuard() throws IOException {
        long episodeId = addEpisode("a");
        File finalFile = fileStore.finalFile(episodeId, "audio/mpeg", null);
        writeBytes(finalFile, 200L);
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        task.localPath = finalFile.getAbsolutePath();
        database.downloadTaskDao().upsert(task);
        guard.setPlaying(episodeId, true);

        service.deleteDownload(episodeId);

        assertNull(repository.findTask(episodeId));
        assertFalse(finalFile.exists());
        assertEquals(1, guard.getRemoved().size());
        assertEquals(Long.valueOf(episodeId), guard.getRemoved().get(0));
    }

    @Test
    public void manualRetryResetsAttemptCount() {
        long episodeId = addEpisode("a");
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.FAILED;
        task.attemptCount = 3;
        database.downloadTaskDao().upsert(task);

        service.retry(episodeId);

        assertEquals(DownloadState.QUEUED, repository.findState(episodeId));
        assertEquals(0, repository.findTask(episodeId).getAttemptCount());
    }

    @Test
    public void loweringQuotaTriggersEviction() throws IOException {
        long older = addCompleted("older", 100L, 1_000L);
        long newer = addCompleted("newer", 100L, 9_000L);

        service.setQuotaBytes(150L);

        assertEquals(150L, settings.getDownloadQuotaBytes());
        assertNull(repository.findTask(older));
        assertNotNull(repository.findTask(newer));
    }

    private long addEpisode(String guid) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = guid;
        episode.title = guid;
        episode.enclosureUrl = "https://example.com/" + guid + ".mp3";
        episode.mimeType = "audio/mpeg";
        return database.episodeDao().insert(episode);
    }

    private long addCompleted(String guid, long size, long accessedAt) throws IOException {
        long episodeId = addEpisode(guid);
        File finalFile = fileStore.finalFile(episodeId, "audio/mpeg", null);
        writeBytes(finalFile, size);
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        task.bytesDownloaded = size;
        task.totalBytes = size;
        task.localPath = finalFile.getAbsolutePath();
        task.lastAccessedAt = accessedAt;
        task.createdAt = accessedAt;
        task.updatedAt = accessedAt;
        database.downloadTaskDao().upsert(task);
        return episodeId;
    }

    private static void writeBytes(File file, long size) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.setLength(size);
        }
    }
}
