package com.localpodcast.core.download;

import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.work.ListenableWorker;
import androidx.work.testing.TestListenableWorkerBuilder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 验证 {@code @HiltWorker} / {@code @AssistedInject} 注解链路可用：
 * Worker 能被 WorkManager 的测试工厂正常构造并执行。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadWorkerTest {

    @Test
    public void workerIsConstructedAndSucceeds() {
        Context context = ApplicationProvider.getApplicationContext();

        DownloadWorker worker = TestListenableWorkerBuilder.from(context, DownloadWorker.class).build();

        ListenableWorker.Result result = worker.doWork();

        assertTrue(result instanceof ListenableWorker.Result.Success);
    }
}
