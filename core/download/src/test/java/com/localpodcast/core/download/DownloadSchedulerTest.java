package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.concurrent.futures.ResolvableFuture;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.ExistingWorkPolicy;
import androidx.work.ListenableWorker;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.WorkerFactory;
import androidx.work.WorkerParameters;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import com.google.common.util.concurrent.ListenableFuture;

/**
 * 下载任务调度单测：唯一任务名、网络要求的传递方式。
 *
 * <p>后台任务框架的网络约束要求网络已被系统验证，在"已连接但未验证"的网络上永远不满足，
 * 下载任务会一直停在排队状态。因此下载请求不声明框架的网络约束，
 * 网络要求改由输入数据传给 Worker 在执行前判断。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadSchedulerTest {

    private Context context;
    private WorkManager workManager;
    private DownloadScheduler scheduler;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
                new Configuration.Builder()
                        .setMinimumLoggingLevel(android.util.Log.DEBUG)
                        .setWorkerFactory(new PendingWorkerFactory())
                        .build());
        workManager = WorkManager.getInstance(context);
        scheduler = new DownloadScheduler(workManager);
    }

    /**
     * 测试环境的 Worker 工厂：返回一个永不结束的 Worker。
     *
     * <p>下载请求不再声明框架的网络约束，因此测试环境中任务会被立刻调度；
     * 让 Worker 停在 RUNNING 才能稳定断言任务的入队、取消与重新入队行为，
     * 而不依赖真实下载或 Hilt 注入。
     */
    private static final class PendingWorkerFactory extends WorkerFactory {
        @Override
        public ListenableWorker createWorker(@NonNull Context appContext,
                                             @NonNull String workerClassName,
                                             @NonNull WorkerParameters params) {
            return new ListenableWorker(appContext, params) {
                @NonNull
                @Override
                public ListenableFuture<Result> startWork() {
                    return ResolvableFuture.create();
                }
            };
        }
    }

    @Test
    public void episodeDownloadUsesUniqueWorkName() {
        assertEquals("episode-download-42", DownloadWorkCanceller.uniqueWorkName(42L));
    }

    @Test
    public void requestDoesNotDeclareAWorkManagerNetworkConstraint() {
        OneTimeWorkRequest request = scheduler.buildRequest(1L, DownloadNetworkPolicy.ANY);

        assertEquals("框架的网络约束要求网络已被系统验证，未验证的网络上会让任务永远排队",
                NetworkType.NOT_REQUIRED,
                request.getWorkSpec().constraints.getRequiredNetworkType());
        assertEquals(1L, request.getWorkSpec().input.getLong(DownloadWorker.KEY_EPISODE_ID, 0L));
    }

    @Test
    public void defaultRequestDoesNotRequireUnmeteredNetwork() {
        OneTimeWorkRequest request = scheduler.buildRequest(1L, DownloadNetworkPolicy.ANY);

        assertFalse(request.getWorkSpec().input.getBoolean(DownloadWorker.KEY_REQUIRE_UNMETERED, true));
    }

    @Test
    public void wifiOnlyRequestCarriesTheUnmeteredRequirement() {
        OneTimeWorkRequest request = scheduler.buildRequest(1L, DownloadNetworkPolicy.UNMETERED);

        assertTrue(request.getWorkSpec().input.getBoolean(DownloadWorker.KEY_REQUIRE_UNMETERED, false));
        assertEquals(NetworkType.NOT_REQUIRED,
                request.getWorkSpec().constraints.getRequiredNetworkType());
    }

    @Test
    public void enqueueRefreshesTheRequestOfAlreadyScheduledWork() throws Exception {
        String name = DownloadWorkCanceller.uniqueWorkName(10L);
        // 旧版本留下的任务带有永远无法满足的网络约束。
        OneTimeWorkRequest legacy = new OneTimeWorkRequest.Builder(DownloadWorker.class)
                .setConstraints(new androidx.work.Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build())
                .setInputData(new androidx.work.Data.Builder()
                        .putLong(DownloadWorker.KEY_EPISODE_ID, 10L)
                        .build())
                .build();
        workManager.enqueueUniqueWork(name, ExistingWorkPolicy.KEEP, legacy);
        assertEquals(NetworkType.CONNECTED, workManager.getWorkInfosForUniqueWork(name).get()
                .get(0).getConstraints().getRequiredNetworkType());

        scheduler.enqueue(10L);

        assertEquals("重新入队应刷新已有任务的请求，去掉永远无法满足的网络约束",
                NetworkType.NOT_REQUIRED,
                workManager.getWorkInfosForUniqueWork(name).get()
                        .get(0).getConstraints().getRequiredNetworkType());
    }

    @Test
    public void enqueueAfterCancelCreatesFreshWork() throws Exception {
        String name = DownloadWorkCanceller.uniqueWorkName(11L);
        scheduler.enqueue(11L);
        scheduler.cancel(11L);

        scheduler.enqueue(11L);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(name).get();
        assertTrue("取消后重新入队应产生可执行的任务",
                infos.stream().anyMatch(info -> info.getState() == WorkInfo.State.ENQUEUED
                        || info.getState() == WorkInfo.State.RUNNING));
    }

    @Test
    public void enqueueCreatesSingleUniqueWorkPerEpisode() throws Exception {
        scheduler.enqueue(5L);
        scheduler.enqueue(5L);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                DownloadWorkCanceller.uniqueWorkName(5L)).get();

        assertEquals(1, infos.size());
        assertTrue("唯一任务应已入队并开始执行",
                infos.get(0).getState() == WorkInfo.State.ENQUEUED
                        || infos.get(0).getState() == WorkInfo.State.RUNNING);
    }

    @Test
    public void differentEpisodesGetSeparateWork() throws Exception {
        scheduler.enqueue(5L);
        scheduler.enqueue(6L);

        assertEquals(1, workManager.getWorkInfosForUniqueWork(
                DownloadWorkCanceller.uniqueWorkName(5L)).get().size());
        assertEquals(1, workManager.getWorkInfosForUniqueWork(
                DownloadWorkCanceller.uniqueWorkName(6L)).get().size());
    }

    @Test
    public void enqueueKeepsExistingWorkSoNoDuplicateTaskIsCreated() throws Exception {
        scheduler.enqueue(7L);
        scheduler.enqueue(7L, DownloadNetworkPolicy.ANY, ExistingWorkPolicy.KEEP);

        assertEquals(1, workManager.getWorkInfosForUniqueWork(
                DownloadWorkCanceller.uniqueWorkName(7L)).get().size());
    }

    @Test
    public void cancelRemovesScheduledWork() throws Exception {
        scheduler.enqueue(8L);

        scheduler.cancel(8L);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                DownloadWorkCanceller.uniqueWorkName(8L)).get();
        assertTrue(infos.isEmpty() || infos.get(0).getState() == WorkInfo.State.CANCELLED);
    }
}
