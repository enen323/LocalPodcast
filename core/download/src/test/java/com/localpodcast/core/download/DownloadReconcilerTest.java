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
import androidx.work.Configuration;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;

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
 * 启动对账与孤儿清理单测（DL-10）：文件缺失修正、分片字节对齐、
 * 残留"下载中"复位与孤儿文件清理。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadReconcilerTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private DownloadFileStore fileStore;
    private DownloadReconciler reconciler;
    private DownloadTestSupport.FixedClock clock;
    private WorkManager workManager;
    private long feedId;

    @Before
    public void setUp() throws IOException {
        Context context = ApplicationProvider.getApplicationContext();
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
                new Configuration.Builder().setMinimumLoggingLevel(android.util.Log.DEBUG).build());
        workManager = WorkManager.getInstance(context);
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        clock = new DownloadTestSupport.FixedClock(2_000_000L);
        repository = new DownloadRepositoryImpl(database, writeQueue, clock);
        fileStore = new DownloadFileStore(folder.newFolder("downloads"));
        reconciler = new DownloadReconciler(repository, fileStore, clock,
                new DownloadScheduler(workManager));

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
    public void completedTaskWithoutFileIsMarkedFailed() throws IOException {
        long episodeId = addEpisode();
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        task.localPath = fileStore.finalFile(episodeId, "audio/mpeg", null).getAbsolutePath();
        database.downloadTaskDao().upsert(task);

        DownloadReconciler.Report report = reconciler.reconcile();

        assertEquals(1, report.getMissingFiles());
        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
        assertNotNull(repository.findTask(episodeId).getErrorMessage());
    }

    @Test
    public void orphanFilesWithoutDatabaseRecordAreDeleted() throws IOException {
        File orphan = fileStore.finalFile(999L, "audio/mpeg", null);
        assertTrue(orphan.createNewFile());

        DownloadReconciler.Report report = reconciler.reconcile();

        assertEquals(1, report.getOrphanFilesDeleted());
        assertFalse(orphan.exists());
    }

    @Test
    public void staleDownloadingTaskIsResetToQueued() {
        long episodeId = addEpisode();
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.DOWNLOADING;
        task.bytesDownloaded = 100L;
        database.downloadTaskDao().upsert(task);

        DownloadReconciler.Report report = reconciler.reconcile();

        assertEquals(1, report.getResetDownloading());
        assertEquals(DownloadState.QUEUED, repository.findState(episodeId));
    }

    @Test
    public void bytesDownloadedIsSyncedWithActualPartFileSize() throws IOException {
        long episodeId = addEpisode();
        File part = fileStore.finalFile(episodeId, "audio/mpeg", null);
        part = fileStore.partFile(part);
        writeBytes(part, 512L);

        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.DOWNLOADING;
        task.bytesDownloaded = 10L;
        database.downloadTaskDao().upsert(task);

        DownloadReconciler.Report report = reconciler.reconcile();

        assertEquals(1, report.getBytesSynced());
        assertEquals(512L, repository.findTask(episodeId).getBytesDownloaded());
    }

    @Test
    public void completedTaskKeepsFileAndResidualPartIsRemoved() throws IOException {
        long episodeId = addEpisode();
        File finalFile = fileStore.finalFile(episodeId, "audio/mpeg", null);
        writeBytes(finalFile, 128L);
        File part = fileStore.partFile(finalFile);
        writeBytes(part, 64L);

        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        task.localPath = finalFile.getAbsolutePath();
        database.downloadTaskDao().upsert(task);

        reconciler.reconcile();

        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
        assertTrue(finalFile.exists());
        assertFalse(part.exists());
    }

    @Test
    public void missingPartFileResetsDownloadedBytesToZero() {
        long episodeId = addEpisode();
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.DOWNLOADING;
        task.bytesDownloaded = 900L;
        database.downloadTaskDao().upsert(task);

        reconciler.reconcile();

        assertEquals(0L, repository.findTask(episodeId).getBytesDownloaded());
        assertNull(fileStore.findPartFile(episodeId));
    }

    private long addEpisode() {
        EpisodeEntity entity = new EpisodeEntity();
        entity.feedId = feedId;
        entity.guid = "guid-" + System.nanoTime();
        entity.title = "剧集";
        entity.enclosureUrl = "https://example.com/a.mp3";
        entity.mimeType = "audio/mpeg";
        return database.episodeDao().insert(entity);
    }

    private static void writeBytes(File file, long size) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.setLength(size);
        }
    }
}
