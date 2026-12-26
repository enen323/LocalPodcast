package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.LocalMediaCheck;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * 本地媒体可用性校验与下载状态修正的单测（验收项 PLAY-09）。
 *
 * <p>覆盖：本地文件存在时可用；下载记录为已完成但文件缺失时，状态被修正为失败
 * 并记录原因；没有下载记录时如实报告。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LocalMediaCheckTest {

    private Context context;
    private AppDatabase database;
    private EpisodeRepositoryImpl repository;
    private SerialWriteQueue writeQueue;
    private long feedId;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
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
    public void anExistingLocalFileIsReportedAsAvailable() throws Exception {
        long episodeId = insertEpisode();
        File file = writeLocalFile("available.mp3");
        upsertDownloadTask(episodeId, DownloadState.COMPLETED, file.getAbsolutePath());

        LocalMediaCheck check = repository.checkLocalMedia(episodeId);

        assertTrue(check.isAvailable());
        assertEquals(file.getAbsolutePath(), check.getLocalPath());
        assertNull(check.getReason());
    }

    @Test
    public void aMissingLocalFileIsReportedAsMissingWithAReadableReason() {
        long episodeId = insertEpisode();
        upsertDownloadTask(episodeId, DownloadState.COMPLETED,
                new File(context.getCacheDir(), "gone.mp3").getAbsolutePath());

        LocalMediaCheck check = repository.checkLocalMedia(episodeId);

        assertTrue(check.isMissing());
        assertFalse(check.isAvailable());
        assertNotNull(check.getReason());
        assertTrue(check.getReason().contains("本地文件缺失"));
    }

    @Test
    public void aMissingLocalFileMarksTheDownloadTaskFailed() {
        long episodeId = insertEpisode();
        upsertDownloadTask(episodeId, DownloadState.COMPLETED,
                new File(context.getCacheDir(), "gone.mp3").getAbsolutePath());

        repository.checkLocalMedia(episodeId);
        awaitWrites();

        DownloadTaskEntity task = database.downloadTaskDao().findByEpisode(episodeId);
        assertNotNull(task);
        assertEquals(DownloadState.FAILED, task.state);
        assertNotNull(task.errorMessage);
        assertTrue(task.errorMessage.contains("本地文件缺失"));
    }

    @Test
    public void findLocalFilePathReturnsNullWhenTheFileIsMissing() {
        long episodeId = insertEpisode();
        upsertDownloadTask(episodeId, DownloadState.COMPLETED,
                new File(context.getCacheDir(), "gone.mp3").getAbsolutePath());

        assertNull(repository.findLocalFilePath(episodeId));
    }

    @Test
    public void findLocalFilePathReturnsThePathWhenTheFileExists() throws Exception {
        long episodeId = insertEpisode();
        File file = writeLocalFile("present.mp3");
        upsertDownloadTask(episodeId, DownloadState.COMPLETED, file.getAbsolutePath());

        assertEquals(file.getAbsolutePath(), repository.findLocalFilePath(episodeId));
    }

    @Test
    public void aDirectoryPathIsNotTreatedAsAvailableLocalMedia() {
        long episodeId = insertEpisode();
        upsertDownloadTask(episodeId, DownloadState.COMPLETED,
                context.getCacheDir().getAbsolutePath());

        LocalMediaCheck check = repository.checkLocalMedia(episodeId);

        assertTrue(check.isMissing());
        assertFalse(check.isAvailable());
    }

    @Test
    public void anEpisodeWithoutDownloadRecordIsReportedAsNone() {
        long episodeId = insertEpisode();

        LocalMediaCheck check = repository.checkLocalMedia(episodeId);

        assertEquals(LocalMediaCheck.State.NONE, check.getState());
        assertFalse(check.isAvailable());
        assertFalse(check.isMissing());
    }

    @Test
    public void anUnfinishedDownloadIsReportedAsPending() {
        long episodeId = insertEpisode();
        upsertDownloadTask(episodeId, DownloadState.DOWNLOADING,
                new File(context.getCacheDir(), "partial.mp3").getAbsolutePath());

        LocalMediaCheck check = repository.checkLocalMedia(episodeId);

        assertEquals(LocalMediaCheck.State.PENDING, check.getState());
        assertFalse(check.isAvailable());
    }

    private long insertEpisode() {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + System.nanoTime();
        episode.title = "剧集";
        episode.enclosureUrl = "https://example.com/a.mp3";
        episode.mimeType = "audio/mpeg";
        return database.episodeDao().insert(episode);
    }

    private void upsertDownloadTask(long episodeId, DownloadState state, String localPath) {
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = state;
        task.localPath = localPath;
        task.createdAt = 1_000L;
        task.updatedAt = 1_000L;
        database.downloadTaskDao().upsert(task);
    }

    private File writeLocalFile(String name) throws IOException {
        File file = new File(context.getCacheDir(), name);
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(new byte[]{1, 2, 3, 4});
        }
        return file;
    }

    /** 等待写队列中的任务执行完毕。 */
    private void awaitWrites() {
        try {
            writeQueue.submitAndWait(() -> null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
