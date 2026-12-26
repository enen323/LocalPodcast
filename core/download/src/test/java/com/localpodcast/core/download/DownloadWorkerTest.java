package com.localpodcast.core.download;

import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.ListenableWorker;
import androidx.work.WorkerParameters;
import androidx.work.testing.TestListenableWorkerBuilder;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 下载 Worker 单测：把任务执行结果映射为 WorkManager 的结果，
 * 并在网络条件不满足时保持排队、记录原因并请求重试。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadWorkerTest {

    private Context context;
    private DownloadTaskRunner runner;
    private DownloadTestSupport.FakeNetworkAvailability network;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        runner = mock(DownloadTaskRunner.class);
        network = new DownloadTestSupport.FakeNetworkAvailability();
    }

    @Test
    public void completedDownloadEndsWithSuccess() {
        when(runner.run(1L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.COMPLETED, "完成"));

        ListenableWorker.Result result = buildWorker(1L, false).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    @Test
    public void retryableFailureIsReportedAsRetry() {
        when(runner.run(2L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.RETRY, "网络错误"));

        ListenableWorker.Result result = buildWorker(2L, false).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Retry);
    }

    @Test
    public void permanentFailureEndsWithSuccess() {
        when(runner.run(3L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.FAILED, "文件不存在"));

        ListenableWorker.Result result = buildWorker(3L, false).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    @Test
    public void missingEpisodeIdIsIgnored() {
        ListenableWorker.Result result = buildWorker(0L, false).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    @Test
    public void withoutNetworkTheDownloadIsNotStartedAndTheTaskKeepsWaiting() {
        network.setConnected(false);

        ListenableWorker.Result result = buildWorker(4L, false).doWork();

        assertTrue("没有网络时应请求重试", result instanceof ListenableWorker.Result.Retry);
        verify(runner, never()).run(org.mockito.ArgumentMatchers.anyLong());
        verify(runner).markWaitingForNetwork(4L, DownloadWorker.MESSAGE_WAITING_FOR_NETWORK);
    }

    @Test
    public void wifiOnlyDownloadWaitsForAnUnmeteredNetwork() {
        network.setUnmetered(false);

        ListenableWorker.Result result = buildWorker(5L, true).doWork();

        assertTrue("当前为计费网络时应请求重试", result instanceof ListenableWorker.Result.Retry);
        verify(runner, never()).run(org.mockito.ArgumentMatchers.anyLong());
        verify(runner).markWaitingForNetwork(5L, DownloadWorker.MESSAGE_WAITING_FOR_UNMETERED);
    }

    @Test
    public void wifiOnlyDownloadStartsOnAnUnmeteredNetwork() {
        network.setUnmetered(true);
        when(runner.run(6L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.COMPLETED, "完成"));

        ListenableWorker.Result result = buildWorker(6L, true).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
        verify(runner).run(6L);
    }

    private DownloadWorker buildWorker(long episodeId, boolean requireUnmetered) {
        return TestListenableWorkerBuilder.from(context, DownloadWorker.class)
                .setInputData(new androidx.work.Data.Builder()
                        .putLong(DownloadWorker.KEY_EPISODE_ID, episodeId)
                        .putBoolean(DownloadWorker.KEY_REQUIRE_UNMETERED, requireUnmetered)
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
