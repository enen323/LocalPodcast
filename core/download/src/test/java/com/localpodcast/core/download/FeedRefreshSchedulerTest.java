package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.localpodcast.core.model.RefreshInterval;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 后台定时刷新调度单测：默认间隔、可选间隔、关闭取消与网络约束（SUB-13）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedRefreshSchedulerTest {

    private Context context;
    private WorkManager workManager;
    private FeedRefreshScheduler scheduler;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
                new Configuration.Builder().setMinimumLoggingLevel(android.util.Log.DEBUG).build());
        workManager = WorkManager.getInstance(context);
        scheduler = new FeedRefreshScheduler(workManager);
    }

    @Test
    public void defaultIntervalIsTwelveHours() {
        assertEquals(TimeUnit.HOURS.toMillis(12),
                scheduler.buildPeriodicRequest(RefreshInterval.DEFAULT)
                        .getWorkSpec().intervalDuration);
    }

    @Test
    public void sixHourIntervalIsApplied() {
        assertEquals(TimeUnit.HOURS.toMillis(6),
                scheduler.buildPeriodicRequest(RefreshInterval.EVERY_6_HOURS)
                        .getWorkSpec().intervalDuration);
    }

    @Test
    public void twentyFourHourIntervalIsApplied() {
        assertEquals(TimeUnit.HOURS.toMillis(24),
                scheduler.buildPeriodicRequest(RefreshInterval.EVERY_24_HOURS)
                        .getWorkSpec().intervalDuration);
    }

    @Test
    public void periodicRequestDoesNotDeclareAWorkManagerNetworkConstraint() {
        assertEquals("框架的网络约束要求网络已被系统验证，未验证的网络上定时刷新会一直不执行",
                NetworkType.NOT_REQUIRED,
                scheduler.buildPeriodicRequest(RefreshInterval.DEFAULT)
                        .getWorkSpec().constraints.getRequiredNetworkType());
    }

    @Test
    public void scheduleEnqueuesUniquePeriodicWork() throws Exception {
        scheduler.applySchedule(RefreshInterval.EVERY_12_HOURS);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                FeedRefreshScheduler.UNIQUE_WORK_NAME).get();

        assertEquals(1, infos.size());
        assertEquals(WorkInfo.State.ENQUEUED, infos.get(0).getState());
        assertEquals(NetworkType.NOT_REQUIRED,
                infos.get(0).getConstraints().getRequiredNetworkType());
    }

    @Test
    public void rescheduleKeepsSingleUniqueWork() throws Exception {
        scheduler.applySchedule(RefreshInterval.EVERY_6_HOURS);
        scheduler.reschedule(RefreshInterval.EVERY_24_HOURS);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                FeedRefreshScheduler.UNIQUE_WORK_NAME).get();

        assertEquals(1, infos.size());
    }

    @Test
    public void disabledIntervalCancelsScheduledWork() throws Exception {
        scheduler.applySchedule(RefreshInterval.EVERY_12_HOURS);
        scheduler.applySchedule(RefreshInterval.DISABLED);

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                FeedRefreshScheduler.UNIQUE_WORK_NAME).get();

        assertTrue(infos.isEmpty()
                || infos.get(0).getState() == WorkInfo.State.CANCELLED);
    }

    @Test
    public void cancelRemovesScheduledWork() throws Exception {
        scheduler.applySchedule(RefreshInterval.EVERY_12_HOURS);
        scheduler.cancel();

        List<WorkInfo> infos = workManager.getWorkInfosForUniqueWork(
                FeedRefreshScheduler.UNIQUE_WORK_NAME).get();

        assertTrue(infos.isEmpty()
                || infos.get(0).getState() == WorkInfo.State.CANCELLED);
    }
}
