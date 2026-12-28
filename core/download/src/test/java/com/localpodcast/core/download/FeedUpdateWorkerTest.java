package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.ListenableWorker;
import androidx.work.WorkerParameters;
import androidx.work.testing.TestListenableWorkerBuilder;

import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.RefreshInterval;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.SettingsRepository;
import com.localpodcast.core.model.repository.SubscriptionUpdateNotifier;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 后台定时刷新 Worker 单测：刷新参与后台更新的订阅、关闭时不执行、失败不影响其它订阅（SUB-13）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedUpdateWorkerTest {

    private Context context;
    private FeedRepository feedRepository;
    private SettingsRepository settingsRepository;
    private SubscriptionUpdateNotifier notifier;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        feedRepository = mock(FeedRepository.class);
        settingsRepository = mock(SettingsRepository.class);
        notifier = mock(SubscriptionUpdateNotifier.class);
        when(feedRepository.refreshAll()).thenReturn(RefreshResult.notModified(304));
    }

    @Test
    public void workerRefreshesSubscriptions() {
        when(settingsRepository.getRefreshInterval()).thenReturn(RefreshInterval.EVERY_12_HOURS);

        ListenableWorker.Result result = buildWorker().doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
        verify(feedRepository, times(1)).refreshAll();
        verify(notifier, times(1)).notifySubscriptionUpdates();
    }

    @Test
    public void workerDoesNothingWhenRefreshIsDisabled() {
        when(settingsRepository.getRefreshInterval()).thenReturn(RefreshInterval.DISABLED);

        ListenableWorker.Result result = buildWorker().doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
        verify(feedRepository, never()).refreshAll();
        verify(notifier, never()).notifySubscriptionUpdates();
    }

    @Test
    public void workerSucceedsWhenRefreshFails() {
        when(settingsRepository.getRefreshInterval()).thenReturn(RefreshInterval.EVERY_12_HOURS);
        when(feedRepository.refreshAll()).thenReturn(RefreshResult.failed("网络错误", 0));

        ListenableWorker.Result result = buildWorker().doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
        verify(feedRepository, times(1)).refreshAll();
    }

    @Test
    public void workerSucceedsWhenRepositoryThrows() {
        when(settingsRepository.getRefreshInterval()).thenReturn(RefreshInterval.EVERY_12_HOURS);
        when(feedRepository.refreshAll()).thenThrow(new IllegalStateException("数据库异常"));

        ListenableWorker.Result result = buildWorker().doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }

    private FeedUpdateWorker buildWorker() {
        return TestListenableWorkerBuilder.from(context, FeedUpdateWorker.class)
                .setWorkerFactory(new androidx.work.WorkerFactory() {
                    @NonNull
                    @Override
                    public ListenableWorker createWorker(@NonNull Context appContext,
                                                       @NonNull String workerClassName,
                                                       @NonNull WorkerParameters parameters) {
                        return new FeedUpdateWorker(appContext, parameters, feedRepository,
                                settingsRepository, notifier);
                    }
                })
                .build();
    }
}
