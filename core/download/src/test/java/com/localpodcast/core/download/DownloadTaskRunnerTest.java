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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/**
 * 下载状态机与并发控制单测（DL-01、DL-02、DL-04、DL-05、DL-09）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadTaskRunnerTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private DownloadTestSupport.FixedClock clock;
    private DownloadTestSupport.FakeEpisodeRepository episodeRepository;
    private DownloadTestSupport.FakeDownloadSettingsRepository settings;
    private DownloadTestSupport.FakeStorageSpaceChecker spaceChecker;
    private DownloadTestSupport.FakeDownloadGuard guard;
    private DownloadFileStore fileStore;
    private EpisodeDownloader downloader;
    private DownloadTaskRunner runner;
    private MockWebServer server;
    private OkHttpClient client;
    private long feedId;

    @Before
    public void setUp() throws IOException {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        clock = new DownloadTestSupport.FixedClock(1_000_000L);
        repository = new DownloadRepositoryImpl(database, writeQueue, clock);
        episodeRepository = new DownloadTestSupport.FakeEpisodeRepository();
        settings = new DownloadTestSupport.FakeDownloadSettingsRepository();
        spaceChecker = new DownloadTestSupport.FakeStorageSpaceChecker(Long.MAX_VALUE);
        guard = new DownloadTestSupport.FakeDownloadGuard();
        fileStore = new DownloadFileStore(folder.newFolder("downloads"));
        server = new MockWebServer();
        server.start();
        client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .build();
        downloader = new EpisodeDownloader(client);
        DownloadQuotaManager quotaManager = new DownloadQuotaManager(repository, fileStore, guard, clock);
        AutoCleanupService autoCleanup = new AutoCleanupService(repository, settings, quotaManager, guard, clock);
        runner = new DownloadTaskRunner(repository, episodeRepository, fileStore, spaceChecker,
                quotaManager, downloader, settings, new DownloadSlotSignal(), clock, autoCleanup);

        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        feed.title = "示例播客";
        feedId = database.feedDao().insert(feed);
    }

    @After
    public void tearDown() throws IOException {
        writeQueue.shutdown();
        database.close();
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void queuedTaskBecomesDownloadingThenCompleted() {
        long episodeId = addEpisode("/media.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));
        repository.markQueued(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = runner.run(episodeId);

        assertEquals(DownloadTaskRunner.Status.COMPLETED, result.getStatus());
        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
        File finalFile = fileStore.findFinalFile(episodeId);
        assertNotNull(finalFile);
        assertTrue(finalFile.exists());
        assertEquals(10L, finalFile.length());
    }

    @Test
    public void completedTaskIsNotQueuedAgain() {
        long episodeId = addEpisode("/media.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));
        repository.markQueued(episodeId, clock.nowMillis());
        runner.run(episodeId);

        repository.markQueued(episodeId, clock.nowMillis());

        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
    }

    @Test
    public void episodeWithoutMediaIsFailedWithoutCrash() {
        // 数据库里有该剧集，但没有可下载的媒体地址。
        EpisodeEntity entity = new EpisodeEntity();
        entity.feedId = feedId;
        entity.guid = "guid-empty";
        entity.title = "空剧集";
        long episodeId = database.episodeDao().insert(entity);
        repository.markQueued(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = runner.run(episodeId);

        assertEquals(DownloadTaskRunner.Status.FAILED, result.getStatus());
        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
    }

    @Test
    public void fiveTasksNeverExceedTwoConcurrentDownloads() throws Exception {
        final AtomicInteger active = new AtomicInteger();
        final AtomicInteger peak = new AtomicInteger();
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                int current = active.incrementAndGet();
                peak.updateAndGet(previous -> Math.max(previous, current));
                try {
                    Thread.sleep(80L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                active.decrementAndGet();
                return new MockResponse().setResponseCode(200).setBody("abcdefghij");
            }
        });

        List<Long> episodeIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            long episodeId = addEpisode("/media-" + i + ".mp3", 10L);
            episodeIds.add(episodeId);
            repository.markQueued(episodeId, clock.nowMillis());
        }

        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Future<DownloadTaskRunner.Result>> futures = new ArrayList<>();
        for (Long episodeId : episodeIds) {
            futures.add(pool.submit(() -> runner.run(episodeId)));
        }
        for (Future<DownloadTaskRunner.Result> future : futures) {
            assertEquals(DownloadTaskRunner.Status.COMPLETED, future.get(60, TimeUnit.SECONDS)
                    .getStatus());
        }
        pool.shutdown();

        assertTrue("并发峰值应不超过 2，实际 " + peak.get(), peak.get() <= 2);
        for (Long episodeId : episodeIds) {
            assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
        }
    }

    @Test
    public void tasksStartInFifoOrder() {
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                try {
                    Thread.sleep(30L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return new MockResponse().setResponseCode(200).setBody("abcdefghij");
            }
        });
        List<Long> episodeIds = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            long episodeId = addEpisode("/media-" + i + ".mp3", 10L);
            episodeIds.add(episodeId);
            repository.markQueued(episodeId, clock.nowMillis() + i);
        }
        // 直接推进队列头：最早入队的任务先被准入。
        assertTrue(repository.tryAdmit(episodeIds.get(0), 2, clock.nowMillis()));
        assertFalse(repository.tryAdmit(episodeIds.get(2), 2, clock.nowMillis()));
        assertTrue(repository.tryAdmit(episodeIds.get(1), 2, clock.nowMillis()));
    }

    @Test
    public void admissionIsDeniedWhenConcurrencySlotsAreFull() {
        long first = addEpisode("/a.mp3", 10L);
        long second = addEpisode("/b.mp3", 10L);
        long third = addEpisode("/c.mp3", 10L);
        repository.markQueued(first, clock.nowMillis());
        repository.markQueued(second, clock.nowMillis() + 1);
        repository.markQueued(third, clock.nowMillis() + 2);

        assertTrue(repository.tryAdmit(first, 2, clock.nowMillis()));
        assertTrue(repository.tryAdmit(second, 2, clock.nowMillis()));
        // 名额已满，第三个任务保持排队。
        assertFalse(repository.tryAdmit(third, 2, clock.nowMillis()));
        assertEquals(DownloadState.QUEUED, repository.findState(third));
    }

    @Test
    public void pauseDuringDownloadStopsWritingAndKeepsPartFile() throws Exception {
        StringBuilder payload = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            payload.append("0123456789");
        }
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody(payload.toString())
                .throttleBody(64, 40, TimeUnit.MILLISECONDS));

        long episodeId = addEpisode("/slow.mp3", (long) payload.length());
        repository.markQueued(episodeId, clock.nowMillis());

        ExecutorService pool = Executors.newSingleThreadExecutor();
        Future<DownloadTaskRunner.Result> future = pool.submit(() -> runner.run(episodeId));

        File partFile = null;
        for (int i = 0; i < 100; i++) {
            partFile = fileStore.findPartFile(episodeId);
            if (partFile != null && partFile.length() > 0L) {
                break;
            }
            Thread.sleep(20L);
        }
        assertNotNull(partFile);
        repository.markPaused(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = future.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(DownloadTaskRunner.Status.PAUSED, result.getStatus());
        assertEquals(DownloadState.PAUSED, repository.findState(episodeId));
        assertTrue("暂停后应保留分片文件", partFile.exists());
        assertTrue(partFile.length() > 0L);
    }

    @Test
    public void retryableFailureIncrementsAttemptAndKeepsTaskQueued() {
        long episodeId = addEpisode("/media.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(500));
        repository.markQueued(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = runner.run(episodeId);

        assertEquals(DownloadTaskRunner.Status.RETRY, result.getStatus());
        assertEquals(DownloadState.QUEUED, repository.findState(episodeId));
        assertEquals(1, repository.findTask(episodeId).getAttemptCount());
    }

    @Test
    public void taskFailsAfterRetryLimitIsExceeded() {
        long episodeId = addEpisode("/media.mp3", 10L);
        for (int i = 0; i < 4; i++) {
            server.enqueue(new MockResponse().setResponseCode(500));
        }
        repository.markQueued(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = null;
        for (int i = 0; i < 4; i++) {
            result = runner.run(episodeId);
        }

        assertEquals(DownloadTaskRunner.Status.FAILED, result.getStatus());
        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
        assertNotNull(repository.findTask(episodeId).getErrorMessage());
        assertEquals(4, repository.findTask(episodeId).getAttemptCount());
    }

    @Test
    public void permanentErrorFailsWithoutRetry() {
        long episodeId = addEpisode("/missing.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(404));
        repository.markQueued(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = runner.run(episodeId);

        assertEquals(DownloadTaskRunner.Status.FAILED, result.getStatus());
        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
        assertEquals(0, repository.findTask(episodeId).getAttemptCount());
    }

    @Test
    public void insufficientDeviceSpaceFailsWithoutLeavingPartFile() {
        long episodeId = addEpisode("/big.mp3", 100L * 1024L * 1024L);
        spaceChecker.setAvailableBytes(1024L * 1024L);
        repository.markQueued(episodeId, clock.nowMillis());

        DownloadTaskRunner.Result result = runner.run(episodeId);

        assertEquals(DownloadTaskRunner.Status.FAILED, result.getStatus());
        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
        assertTrue(repository.findTask(episodeId).getErrorMessage().contains("空间"));
        assertNull(fileStore.findPartFile(episodeId));
    }

    @Test
    public void spaceCheckRequiresMediaSizeTimesPointOneAndAtLeastFiftyMegabytes() {
        long megabyte = 1024L * 1024L;

        // 媒体 10MB：需求为 max(11MB, 50MB) = 50MB。
        spaceChecker.setAvailableBytes(49L * megabyte);
        assertFalse(runner.hasEnoughSpace(fileStore.getRootDirectory(), 10L * megabyte));
        spaceChecker.setAvailableBytes(50L * megabyte);
        assertTrue(runner.hasEnoughSpace(fileStore.getRootDirectory(), 10L * megabyte));

        // 媒体 100MB：需求为 max(110MB, 50MB) = 110MB。
        spaceChecker.setAvailableBytes(105L * megabyte);
        assertFalse(runner.hasEnoughSpace(fileStore.getRootDirectory(), 100L * megabyte));
        spaceChecker.setAvailableBytes(120L * megabyte);
        assertTrue(runner.hasEnoughSpace(fileStore.getRootDirectory(), 100L * megabyte));
    }

    /** 新增剧集：同时写入数据库与测试替身。 */
    private long addEpisode(String path, Long sizeBytes) {
        EpisodeEntity entity = new EpisodeEntity();
        entity.feedId = feedId;
        entity.guid = "guid-" + path;
        entity.title = "剧集 " + path;
        entity.enclosureUrl = server.url(path).toString();
        entity.mimeType = "audio/mpeg";
        entity.sizeBytes = sizeBytes;
        long episodeId = database.episodeDao().insert(entity);
        episodeRepository.addEpisode(episodeId, server.url(path).toString(), sizeBytes);
        return episodeId;
    }
}
