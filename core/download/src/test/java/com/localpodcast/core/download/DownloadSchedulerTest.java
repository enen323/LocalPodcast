package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 下载任务调度单测（DL-01、DL-06）：唯一任务名、网络约束与"仅 Wi-Fi"约束。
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
                new Configuration.Builder().setMinimumLoggingLevel(android.util.Log.DEBUG).build());
        workManager = WorkManager.getInstance(context);
        scheduler = new DownloadScheduler(workManager);
    }

    @Test
    public void episodeDownloadUsesUniqueWorkName() {
        assertEquals("episode-download-42", DownloadWorkCanceller.uniqueWorkName(42L));
    }

    @Test
    public void requestDeclaresConnectedNetworkConstraint() {
        OneTimeWorkRequest request = scheduler.buildRequest(1L, NetworkType.CONNECTED);

        assertEquals(NetworkType.CONNECTED, request.getWorkSpec().constraints.getRequiredNetworkType());
        assertEquals(1L, request.getWorkSpec().input.getLong(DownloadWorker.KEY_EPISODE_ID, 0L));
    }

    @Test
    public void wifiOnlyRequestDeclaresUnmeteredNetwork() {
        OneTimeWorkRequest request = scheduler.buildRequest(1L, NetworkType.UNMETERED);

        assertEquals(NetworkType.UNMETERED, request.getWorkSpec().constraints.getRequiredNetworkType());
    }

    @Test
    public void enqueueCreatesSingleUniqueWorkPerEpisode() throws Exception {
        scheduler.enqueue(5L);
        scheduler.enqueue(5L);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                DownloadWorkCanceller.uniqueWorkName(5L)).get();

        assertEquals(1, infos.size());
        assertEquals(WorkInfo.State.ENQUEUED, infos.get(0).getState());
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
        scheduler.enqueue(7L, NetworkType.CONNECTED, ExistingWorkPolicy.KEEP);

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
