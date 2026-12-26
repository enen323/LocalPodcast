package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.ListenableWorker;
import androidx.work.WorkerParameters;
import androidx.work.testing.TestListenableWorkerBuilder;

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
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 下载任务端到端单测：排队中的任务经由 {@link DownloadWorker} 执行，
 * 状态从"排队中"推进到"下载中"再到"已完成"，失败与重试路径不破坏状态。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadWorkerFlowTest {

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
    private DownloadTaskRunner runner;
    private DownloadTestSupport.FakeNetworkAvailability network;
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
        network = new DownloadTestSupport.FakeNetworkAvailability();
        server = new MockWebServer();
        server.start();
        client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.SECONDS)
                .build();
        DownloadQuotaManager quotaManager =
                new DownloadQuotaManager(repository, fileStore, guard, clock);
        AutoCleanupService autoCleanup =
                new AutoCleanupService(repository, settings, quotaManager, guard, clock);
        runner = new DownloadTaskRunner(repository, episodeRepository, fileStore, spaceChecker,
                quotaManager, new EpisodeDownloader(client), settings, new DownloadSlotSignal(),
                clock, autoCleanup);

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
    public void queuedTaskIsDownloadedAndMarkedCompleted() {
        long episodeId = addEpisode("/media.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));
        repository.markQueued(episodeId, clock.nowMillis());

        ListenableWorker.Result result = buildWorker(episodeId).doWork();

        assertTrue("下载成功应返回成功结果", result instanceof ListenableWorker.Result.Success);
        assertEquals(DownloadState.COMPLETED, repository.findState(episodeId));
        File finalFile = fileStore.findFinalFile(episodeId);
        assertNotNull("下载完成后应存在最终文件", finalFile);
        assertTrue(finalFile.exists());
        assertEquals(10L, finalFile.length());
    }

    @Test
    public void serverErrorKeepsTheTaskQueuedAndRequestsRetry() {
        long episodeId = addEpisode("/media.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(503));
        repository.markQueued(episodeId, clock.nowMillis());

        ListenableWorker.Result result = buildWorker(episodeId).doWork();

        assertTrue("可重试故障应返回重试结果", result instanceof ListenableWorker.Result.Retry);
        assertEquals(DownloadState.QUEUED, repository.findState(episodeId));
        assertEquals(1, repository.findTask(episodeId).getAttemptCount());
    }

    @Test
    public void repeatedFailuresMarkTheTaskFailed() {
        long episodeId = addEpisode("/media.mp3", 10L);
        repository.markQueued(episodeId, clock.nowMillis());

        for (int attempt = 0; attempt <= DownloadTaskRunner.MAX_ATTEMPTS; attempt++) {
            server.enqueue(new MockResponse().setResponseCode(503));
            buildWorker(episodeId).doWork();
        }

        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
        assertTrue(repository.findTask(episodeId).getErrorMessage().contains("下载失败"));
    }

    @Test
    public void permanentFailureMarksTheTaskFailed() {
        long episodeId = addEpisode("/media.mp3", 10L);
        server.enqueue(new MockResponse().setResponseCode(404));
        repository.markQueued(episodeId, clock.nowMillis());

        ListenableWorker.Result result = buildWorker(episodeId).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
        assertEquals(DownloadState.FAILED, repository.findState(episodeId));
    }

    private long addEpisode(String path, long sizeBytes) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + path;
        episode.title = "剧集 " + path;
        episode.enclosureUrl = server.url(path).toString();
        episode.mimeType = "audio/mpeg";
        episode.sizeBytes = sizeBytes;
        long episodeId = database.episodeDao().insert(episode);
        episodeRepository.addEpisode(episodeId, server.url(path).toString(), sizeBytes);
        return episodeId;
    }

    private DownloadWorker buildWorker(long episodeId) {
        return TestListenableWorkerBuilder.from(ApplicationProvider.getApplicationContext(),
                        DownloadWorker.class)
                .setInputData(new androidx.work.Data.Builder()
                        .putLong(DownloadWorker.KEY_EPISODE_ID, episodeId)
                        .build())
                .setWorkerFactory(new androidx.work.WorkerFactory() {
                    @NonNull
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                                                       @NonNull String workerClassName,
                                                       @NonNull WorkerParameters parameters) {
                        return new DownloadWorker(appContext, parameters, runner, network);
                    }
                })
                .build();
    }
}
