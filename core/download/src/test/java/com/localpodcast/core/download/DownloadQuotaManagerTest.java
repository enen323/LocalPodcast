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
import com.localpodcast.core.model.DownloadTaskItem;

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
import java.util.Collections;
import java.util.List;

/**
 * 存储配额与淘汰单测（DL-08）：LRU 淘汰、正在播放保护、配额不足与调低配额。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadQuotaManagerTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private DownloadFileStore fileStore;
    private DownloadQuotaManager quotaManager;
    private DownloadTestSupport.FixedClock clock;
    private DownloadTestSupport.FakeDownloadGuard guard;
    private long feedId;

    @Before
    public void setUp() throws IOException {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        clock = new DownloadTestSupport.FixedClock(3_000_000L);
        repository = new DownloadRepositoryImpl(database, writeQueue, clock);
        fileStore = new DownloadFileStore(folder.newFolder("downloads"));
        guard = new DownloadTestSupport.FakeDownloadGuard();
        quotaManager = new DownloadQuotaManager(repository, fileStore, guard, clock);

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
    public void downloadWithinQuotaDoesNotEvictAnything() throws IOException {
        long episodeId = addCompletedDownload(1L, 100L, 1_000L);

        assertTrue(quotaManager.ensureQuota(500L, 10_000L));

        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
        assertNotNull(fileStore.findFinalFile(episodeId));
    }

    @Test
    public void oldestDownloadIsEvictedFirstWhenQuotaIsExceeded() throws IOException {
        long oldest = addCompletedDownload(1L, 100L, 1_000L);
        long newer = addCompletedDownload(2L, 100L, 2_000L);

        // 已用 200 字节，再需要 100 字节，配额 200 字节：只需淘汰最旧的一份。
        assertTrue(quotaManager.ensureQuota(100L, 200L));

        assertNull(repository.findTask(oldest));
        assertNull(fileStore.findFinalFile(oldest));
        assertNotNull(repository.findTask(newer));
    }

    @Test
    public void currentlyPlayingDownloadIsNeverEvicted() throws IOException {
        long playing = addCompletedDownload(1L, 100L, 1_000L);
        long other = addCompletedDownload(2L, 100L, 2_000L);
        guard.setPlaying(playing, true);

        // 配额只够保留正在播放的那一份：其它可淘汰项用尽后应失败。
        assertFalse(quotaManager.ensureQuota(1_000L, 150L));

        assertNotNull(repository.findTask(playing));
        assertEquals(DownloadState.COMPLETED, repository.findState(playing));
        assertNull(repository.findTask(other));
    }

    @Test
    public void evictableDownloadsAreRemovedBeforeFailing() throws IOException {
        long first = addCompletedDownload(1L, 100L, 1_000L);
        long second = addCompletedDownload(2L, 100L, 2_000L);

        assertFalse(quotaManager.ensureQuota(10_000L, 50L));

        assertNull(repository.findTask(first));
        assertNull(repository.findTask(second));
    }

    @Test
    public void loweringQuotaTriggersImmediateEviction() throws IOException {
        long oldest = addCompletedDownload(1L, 100L, 1_000L);
        long newer = addCompletedDownload(2L, 100L, 5_000L);

        int evicted = quotaManager.evictToFit(150L);

        assertEquals(1, evicted);
        assertNull(repository.findTask(oldest));
        assertNotNull(repository.findTask(newer));
    }

    @Test
    public void usedSpaceIsSummedFromActualFiles() throws IOException {
        addCompletedDownload(1L, 100L, 1_000L);
        addCompletedDownload(2L, 250L, 2_000L);

        assertEquals(350L, repository.getUsedBytes());
    }

    @Test
    public void evictionCandidatesAreOrderedByLeastRecentlyUsed() throws IOException {
        long older = addCompletedDownload(1L, 100L, 1_000L);
        long newer = addCompletedDownload(2L, 100L, 5_000L);

        List<DownloadTaskItem> candidates = repository.findEvictionCandidates(Collections.emptyList());

        assertEquals(2, candidates.size());
        assertEquals(older, candidates.get(0).getEpisodeId());
        assertEquals(newer, candidates.get(1).getEpisodeId());
    }

    @Test
    public void protectedEpisodesAreExcludedFromCandidates() throws IOException {
        long older = addCompletedDownload(1L, 100L, 1_000L);
        long newer = addCompletedDownload(2L, 100L, 5_000L);

        List<DownloadTaskItem> candidates =
                repository.findEvictionCandidates(Collections.singletonList(older));

        assertEquals(1, candidates.size());
        assertEquals(newer, candidates.get(0).getEpisodeId());
    }

    private long addCompletedDownload(long index, long size, long accessedAt) throws IOException {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + index;
        episode.title = "剧集 " + index;
        episode.enclosureUrl = "https://example.com/a" + index + ".mp3";
        episode.mimeType = "audio/mpeg";
        long episodeId = database.episodeDao().insert(episode);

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
        task.lastAccessedAt = accessedAt;
        task.createdAt = accessedAt;
        task.updatedAt = accessedAt;
        database.downloadTaskDao().upsert(task);
        return episodeId;
    }
}
