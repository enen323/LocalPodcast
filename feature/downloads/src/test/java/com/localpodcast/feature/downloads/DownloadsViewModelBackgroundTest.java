package com.localpodcast.feature.downloads;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 下载管理页的后台发布单测。
 *
 * <p>下载管理页会在后台线程读取配额并重建界面状态：界面状态只能用
 * {@code postValue} 发布，{@code setValue} 只允许在主线程调用，
 * 在后台线程调用会抛出异常并导致进程崩溃。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DownloadsViewModelBackgroundTest {

    private MutableLiveData<List<DownloadTaskItem>> tasks;
    private MutableLiveData<Long> usedBytes;
    private DownloadRepository repository;
    private DownloadSettingsRepository settings;

    @Before
    public void setUp() {
        tasks = new MutableLiveData<>(new ArrayList<>());
        usedBytes = new MutableLiveData<>(0L);
        repository = mock(DownloadRepository.class);
        when(repository.observeTasks()).thenReturn(tasks);
        when(repository.observeUsedBytes()).thenReturn(usedBytes);
        settings = mock(DownloadSettingsRepository.class);
        when(settings.getDownloadQuotaBytes()).thenReturn(1024L * 1024L * 1024L);
    }

    @Test
    public void readingTheQuotaOnABackgroundThreadDoesNotCrash() throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        DownloadsViewModel viewModel = new DownloadsViewModel(repository,
                mock(DownloadService.class), settings, mock(DownloadGuard.class),
                backgroundRunner(failure, done), fixedClock());
        viewModel.getState().observeForever(state -> {
        });

        assertTrue("后台任务应在限定时间内完成", done.await(5, TimeUnit.SECONDS));
        assertNull("后台线程发布界面状态不应抛出异常：" + failure.get(), failure.get());
        assertEquals(1024L * 1024L * 1024L, settings.getDownloadQuotaBytes());
    }

    /** 与生产环境一致的后台执行器：任务在独立线程执行。 */
    private static TaskRunner backgroundRunner(AtomicReference<Throwable> failure,
                                               CountDownLatch done) {
        return task -> {
            Thread thread = new Thread(() -> {
                try {
                    task.run();
                } catch (Throwable throwable) {
                    failure.set(throwable);
                } finally {
                    done.countDown();
                }
            });
            thread.start();
        };
    }

    private static Clock fixedClock() {
        return () -> 42L;
    }
}
