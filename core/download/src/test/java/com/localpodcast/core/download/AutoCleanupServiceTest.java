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
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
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
import java.util.List;

/**
 * 自动清理单测（DL-13）：保留条数、超期天数、收藏与播放中保护。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoCleanupServiceTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private static final long NOW = 1_700_000_000_000L;

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private DownloadFileStore fileStore;
    private DownloadTestSupport.FixedClock clock;
    private DownloadTestSupport.FakeDownloadSettingsRepository settings;
    private DownloadTestSupport.FakeDownloadGuard guard;
    private AutoCleanupService service;
    private long feedId;

    @Before
    public void setUp() throws IOException {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        clock = new DownloadTestSupport.FixedClock(NOW);
        repository = new DownloadRepositoryImpl(database, writeQueue, clock);
        fileStore = new DownloadFileStore(folder.newFolder("downloads"));
        settings = new DownloadTestSupport.FakeDownloadSettingsRepository();
        guard = new DownloadTestSupport.FakeDownloadGuard();
        DownloadQuotaManager quotaManager = new DownloadQuotaManager(repository, fileStore, guard, clock);
        service = new AutoCleanupService(repository, settings, quotaManager, guard, clock);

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
    public void cleanupDoesNothingWhenDisabled() throws IOException {
        settings.setAutoCleanupEnabled(false);
        long episodeId = addDownloaded("old", 100L, false, NOW - 100L * AutoCleanupService.DAY_MS);

        AutoCleanupService.Report report = service.evaluate();

        assertEquals(0, report.getCleanedCount());
        assertNotNull(repository.findTask(episodeId));
    }

    @Test
    public void unplayedDownloadsBeyondKeepCountAreCleaned() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupKeepUnplayed(2);
        long newest = addDownloaded("a", 300L, false, null);
        long middle = addDownloaded("b", 200L, false, null);
        long oldest = addDownloaded("c", 100L, false, null);

        AutoCleanupService.Report report = service.evaluate();

        assertEquals(1, report.getCleanedCount());
        assertEquals(oldest, (long) report.getCleanedEpisodeIds().get(0));
        assertNotNull(repository.findTask(newest));
        assertNotNull(repository.findTask(middle));
        assertNull(repository.findTask(oldest));
        assertNull(fileStore.findFinalFile(oldest));
    }

    @Test
    public void playedDownloadsExceedingRetentionDaysAreCleaned() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupDeleteAfterDays(7);
        long expired = addDownloaded("old", 100L, true, NOW - 8L * AutoCleanupService.DAY_MS);
        long fresh = addDownloaded("new", 100L, true, NOW - 6L * AutoCleanupService.DAY_MS);

        AutoCleanupService.Report report = service.evaluate();

        assertEquals(1, report.getCleanedCount());
        assertEquals(expired, (long) report.getCleanedEpisodeIds().get(0));
        assertNull(repository.findTask(expired));
        assertNotNull(repository.findTask(fresh));
    }

    @Test
    public void exactlyAtRetentionBoundaryIsCleaned() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupDeleteAfterDays(7);
        long boundary = addDownloaded("boundary", 100L, true,
                NOW - 7L * AutoCleanupService.DAY_MS);

        service.evaluate();

        assertNull(repository.findTask(boundary));
    }

    @Test
    public void favoritesAreNeverCleaned() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupDeleteAfterDays(7);
        long favorite = addDownloaded("favorite", 100L, true,
                NOW - 30L * AutoCleanupService.DAY_MS);
        database.episodeDao().updateFavorite(favorite, true, NOW);

        AutoCleanupService.Report report = service.evaluate();

        assertEquals(0, report.getCleanedCount());
        assertNotNull(repository.findTask(favorite));
    }

    @Test
    public void currentlyPlayingDownloadsAreNeverCleaned() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupDeleteAfterDays(7);
        long playing = addDownloaded("playing", 100L, true,
                NOW - 30L * AutoCleanupService.DAY_MS);
        guard.setPlaying(playing, true);

        AutoCleanupService.Report report = service.evaluate();

        assertEquals(0, report.getCleanedCount());
        assertNotNull(repository.findTask(playing));
    }

    @Test
    public void downloadingTasksAreNotTouched() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupKeepUnplayed(0);
        long episodeId = addEpisode("active");
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.DOWNLOADING;
        database.downloadTaskDao().upsert(task);

        service.evaluate();

        assertEquals(DownloadState.DOWNLOADING, repository.findState(episodeId));
    }

    @Test
    public void cleanedDownloadsRemoveFilesAndUpdateUsage() throws IOException {
        settings.setAutoCleanupEnabled(true);
        settings.setAutoCleanupKeepUnplayed(0);
        long episodeId = addDownloaded("old", 100L, false, null);

        assertEquals(100L, repository.getUsedBytes());
        service.evaluate();

        assertEquals(0L, repository.getUsedBytes());
        assertNull(fileStore.findFinalFile(episodeId));
    }

    /**
     * 新增一个已下载完成的剧集。
     *
     * @param guid          标识
     * @param size          文件大小
     * @param completed     是否已听完
     * @param lastPlayedAt  最后播放时间，可为 null
     */
    private long addDownloaded(String guid, long size, boolean completed, Long lastPlayedAt)
            throws IOException {
        long episodeId = addEpisode(guid);
        File finalFile = fileStore.finalFile(episodeId, "audio/mpeg", null);
        try (RandomAccessFile raf = new RandomAccessFile(finalFile, "rw")) {
            raf.setLength(size);
        }
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        task.bytesDownloaded = size;
        task.totalBytes = size;
        task.localPath = finalFile.getAbsolutePath();
        task.createdAt = NOW;
        task.updatedAt = NOW;
        database.downloadTaskDao().upsert(task);
        if (completed || lastPlayedAt != null) {
            PlaybackProgressEntity progress = new PlaybackProgressEntity();
            progress.episodeId = episodeId;
            progress.completed = completed;
            progress.lastPlayedAt = lastPlayedAt;
            progress.updatedAt = NOW;
            database.playbackProgressDao().upsert(progress);
        }
        return episodeId;
    }

    private long addEpisode(String guid) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = guid;
        episode.title = guid;
        episode.enclosureUrl = "https://example.com/" + guid + ".mp3";
        episode.mimeType = "audio/mpeg";
        episode.publishedAt = NOW;
        episode.addedAt = NOW;
        episode.updatedAt = NOW;
        return database.episodeDao().insert(episode);
    }
}
