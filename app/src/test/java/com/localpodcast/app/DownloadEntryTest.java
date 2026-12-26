package com.localpodcast.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Looper;

import androidx.hilt.work.HiltWorkerFactory;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.Configuration;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.TestDriver;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.repository.DownloadService;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowConnectivityManager;
import org.robolectric.shadows.ShadowNetwork;
import org.robolectric.shadows.ShadowNetworkInfo;
import org.robolectric.shadows.ShadowStatFs;

import static org.robolectric.Shadows.shadowOf;

import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

/**
 * 下载入口端到端单测：界面层的下载操作经由服务、调度器与后台任务框架，
 * 最终由 Hilt 创建的下载 Worker 执行，状态从"排队中"推进到"已完成"。
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
@Config(application = HiltTestApplication.class, sdk = 34)
public class DownloadEntryTest {

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    AppDatabase database;

    @Inject
    DownloadService downloadService;

    @Inject
    HiltWorkerFactory workerFactory;

    private Context context;
    private MockWebServer server;
    private ExecutorService worker;

    @Before
    public void setUp() throws Exception {
        hiltRule.inject();
        context = ApplicationProvider.getApplicationContext();
        // 用应用真实的 Hilt WorkerFactory 初始化后台任务框架：@HiltWorker 才能被创建。
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
                new Configuration.Builder().setWorkerFactory(workerFactory).build(),
                WorkManagerTestInitHelper.ExecutorsMode.PRESERVE_EXECUTORS);
        // 下载 Worker 在真正发起请求前会检查网络是否可用；为测试环境准备一个已连接网络。
        ConnectivityManager connectivity =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        ShadowConnectivityManager shadowConnectivity = shadowOf(connectivity);
        Network network = ShadowNetwork.newInstance(1);
        NetworkInfo info = ShadowNetworkInfo.newInstance(
                NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI, 0, true, NetworkInfo.State.CONNECTED);
        shadowConnectivity.addNetwork(network, info);
        shadowConnectivity.setActiveNetworkInfo(info);
        NetworkCapabilities capabilities = new NetworkCapabilities();
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
        shadowConnectivity.setNetworkCapabilities(network, capabilities);
        server = new MockWebServer();
        server.start();
        worker = Executors.newSingleThreadExecutor();
        File downloads = context.getExternalFilesDir(null);
        if (downloads != null) {
            ShadowStatFs.registerStats(downloads, 1_000_000, 1_000_000, 1_000_000);
        }
    }

    @After
    public void tearDown() throws Exception {
        worker.shutdownNow();
        database.close();
        server.shutdown();
    }

    @Test
    public void enqueuedDownloadIsExecutedByTheHiltWorker() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));
        long episodeId = onWorker(() -> insertEpisode(server.url("/episode.mp3").toString()));

        onWorker(() -> {
            downloadService.enqueue(episodeId);
            return null;
        });

        assertEquals(DownloadState.QUEUED, onWorker(() -> database.downloadTaskDao()
                .findByEpisode(episodeId).state));
        List<WorkInfo> workInfos = WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork("episode-download-" + episodeId).get();
        assertEquals("下载任务应已入队", 1, workInfos.size());

        TestDriver driver = WorkManagerTestInitHelper.getTestDriver(context);
        driver.setAllConstraintsMet(workInfos.get(0).getId());

        DownloadTaskEntity task = awaitState(episodeId, DownloadState.COMPLETED);
        assertEquals("下载完成后状态应为已完成", DownloadState.COMPLETED, task.state);
        assertNotNull("应记录本地文件路径", task.localPath);
        assertTrue("本地文件应真实存在", new File(task.localPath).exists());
        assertEquals("应真正发出下载请求", 1, server.getRequestCount());
    }

    @Test
    public void downloadAllQueuesEveryUndownloadedEpisode() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));
        long feedId = onWorker(this::insertFeed);
        long first = onWorker(() -> insertEpisode(feedId, server.url("/first.mp3").toString()));
        long second = onWorker(() -> insertEpisode(feedId, server.url("/second.mp3").toString()));

        onWorker(() -> {
            downloadService.enqueueAll(feedId);
            return null;
        });

        assertEquals(DownloadState.QUEUED, onWorker(() -> database.downloadTaskDao()
                .findByEpisode(first).state));
        assertEquals(DownloadState.QUEUED, onWorker(() -> database.downloadTaskDao()
                .findByEpisode(second).state));
    }

    /** 等待下载任务到达目标状态。 */
    private DownloadTaskEntity awaitState(long episodeId, DownloadState expected) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000L;
        DownloadTaskEntity task = null;
        while (System.currentTimeMillis() < deadline) {
            // 后台任务框架会向主线程投递消息，需要驱动主线程消息队列。
            shadowOf(Looper.getMainLooper()).idle();
            task = onWorker(() -> database.downloadTaskDao().findByEpisode(episodeId));
            if (task != null && task.state == expected) {
                return task;
            }
            if (task != null && task.state == DownloadState.FAILED) {
                break;
            }
            Thread.sleep(50L);
        }
        assertNotNull("下载任务记录不应为空", task);
        return task;
    }

    /** 在后台线程执行数据库操作：Room 不允许在主线程访问数据库。 */
    private <T> T onWorker(Callable<T> action) throws Exception {
        Future<T> future = worker.submit(action);
        return future.get(60, TimeUnit.SECONDS);
    }

    private long insertFeed() {
        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed-" + System.nanoTime() + ".xml";
        feed.title = "示例播客";
        return database.feedDao().insert(feed);
    }

    private long insertEpisode(String url) {
        return insertEpisode(insertFeed(), url);
    }

    private long insertEpisode(long feedId, String url) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + System.nanoTime();
        episode.title = "剧集";
        episode.enclosureUrl = url;
        episode.mimeType = "audio/mpeg";
        return database.episodeDao().insert(episode);
    }
}
