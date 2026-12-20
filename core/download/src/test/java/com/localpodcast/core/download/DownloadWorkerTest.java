package com.localpodcast.core.download;

import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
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
 * 下载 Worker 单测：把任务执行结果映射为 WorkManager 的结果。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadWorkerTest {

    private Context context;
    private DownloadTaskRunner runner;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        runner = mock(DownloadTaskRunner.class);
    }

    @Test
    public void completedDownloadEndsWithSuccess() {
        when(runner.run(1L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.COMPLETED, "完成"));

        ListenableWorker.Result result = buildWorker(1L).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    @Test
    public void retryableFailureIsReportedAsRetry() {
        when(runner.run(2L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.RETRY, "网络错误"));

        ListenableWorker.Result result = buildWorker(2L).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Retry);
    }

    @Test
    public void permanentFailureEndsWithSuccess() {
        when(runner.run(3L)).thenReturn(
                new DownloadTaskRunner.Result(DownloadTaskRunner.Status.FAILED, "文件不存在"));

        ListenableWorker.Result result = buildWorker(3L).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    @Test
    public void missingEpisodeIdIsIgnored() {
        ListenableWorker.Result result = buildWorker(0L).doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    private DownloadWorker buildWorker(long episodeId) {
        return TestListenableWorkerBuilder.from(context, DownloadWorker.class)
                .setInputData(new androidx.work.Data.Builder()
                        .putLong(DownloadWorker.KEY_EPISODE_ID, episodeId)
                        .build())
                .setWorkerFactory(new androidx.work.WorkerFactory() {
                    @NonNull
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                                                       @NonNull String workerClassName,
                                                       @NonNull WorkerParameters parameters) {
                        return new DownloadWorker(appContext, parameters, runner);
                    }
                })
                .build();
    }
}
