package com.localpodcast.feature.downloads;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadSettings;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 下载管理页 ViewModel 单测：任务列表、筛选、空间占用与暂停/继续/取消/重试/删除操作。
 */
public class DownloadsViewModelTest {

    private static final long FIXED_NOW = 42L;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private MutableLiveData<List<DownloadTaskItem>> tasks;
    private MutableLiveData<Long> usedBytes;
    private DownloadRepository repository;
    private DownloadService downloadService;
    private FakeDownloadSettingsRepository settings;
    private FakeDownloadGuard guard;
    private DownloadsViewModel viewModel;

    @Before
    public void setUp() {
        tasks = new MutableLiveData<>(new ArrayList<>());
        usedBytes = new MutableLiveData<>(0L);
        repository = mock(DownloadRepository.class);
        when(repository.observeTasks()).thenReturn(tasks);
        when(repository.observeUsedBytes()).thenReturn(usedBytes);
        downloadService = mock(DownloadService.class);
        settings = new FakeDownloadSettingsRepository();
        guard = new FakeDownloadGuard();
        viewModel = new DownloadsViewModel(repository, downloadService, settings, guard,
                Runnable::run, fixedClock());
        // 激活状态数据流，使 Room LiveData 开始推送。
        viewModel.getState().observeForever(state -> {
        });
    }

    @Test
    public void loadingStartsDisabled() {
        LiveDataValue<Boolean> loading = new LiveDataValue<>(viewModel.getLoading());

        assertFalse(Boolean.TRUE.equals(loading.value()));
    }

    @Test
    public void refreshedAtComesFromInjectedClock() {
        assertEquals(Long.valueOf(FIXED_NOW), viewModel.getRefreshedAt().getValue());
    }

    @Test
    public void tasksAreExposedInState() {
        tasks.setValue(Arrays.asList(
                task(1L, DownloadState.DOWNLOADING),
                task(2L, DownloadState.COMPLETED)));

        DownloadsUiState state = viewModel.getState().getValue();

        assertNotNull(state);
        assertEquals(2, state.getItems().size());
        assertFalse(state.isEmpty());
    }

    @Test
    public void emptyListShowsEmptyState() {
        DownloadsUiState state = viewModel.getState().getValue();

        assertNotNull(state);
        assertTrue(state.isEmpty());
    }

    @Test
    public void filterSelectsOnlyMatchingStates() {
        tasks.setValue(Arrays.asList(
                task(1L, DownloadState.DOWNLOADING),
                task(2L, DownloadState.QUEUED),
                task(3L, DownloadState.COMPLETED),
                task(4L, DownloadState.FAILED)));

        viewModel.selectFilter(DownloadFilter.DOWNLOADING);
        assertEquals(1, viewModel.getState().getValue().getItems().size());

        viewModel.selectFilter(DownloadFilter.COMPLETED);
        assertEquals(1, viewModel.getState().getValue().getItems().size());

        viewModel.selectFilter(DownloadFilter.ALL);
        assertEquals(4, viewModel.getState().getValue().getItems().size());
    }

    @Test
    public void usageIsReportedFromRepository() {
        usedBytes.setValue(1234L);

        assertEquals(1234L, viewModel.getState().getValue().getUsedBytes());
        assertEquals(DownloadSettings.DEFAULT_QUOTA_BYTES,
                viewModel.getState().getValue().getQuotaBytes());
    }

    @Test
    public void pauseDelegatesToDownloadService() {
        viewModel.pause(7L);

        verify(downloadService).pause(7L);
    }

    @Test
    public void resumeDelegatesToDownloadService() {
        viewModel.resume(7L);

        verify(downloadService).resume(7L);
    }

    @Test
    public void cancelDelegatesToDownloadService() {
        viewModel.cancel(7L);

        verify(downloadService).cancel(7L);
    }

    @Test
    public void retryDelegatesToDownloadService() {
        viewModel.retry(7L);

        verify(downloadService).retry(7L);
    }

    @Test
    public void deleteDelegatesToDownloadService() {
        viewModel.delete(7L);

        verify(downloadService).deleteDownload(7L);
    }

    @Test
    public void quotaChangeDelegatesToDownloadService() {
        viewModel.setQuotaBytes(500L * 1024L * 1024L);

        verify(downloadService).setQuotaBytes(500L * 1024L * 1024L);
    }

    @Test
    public void currentlyPlayingIsReportedThroughTheGuard() {
        assertFalse(viewModel.isCurrentlyPlaying(3L));

        guard.playing = 3L;

        assertTrue(viewModel.isCurrentlyPlaying(3L));
    }

    private static DownloadTaskItem task(long episodeId, DownloadState state) {
        return new DownloadTaskItem(episodeId, 1L, "剧集 " + episodeId, "示例播客", state,
                0L, 100L, null, null, 0, 0L, 0L, null, null, null);
    }

    private static Clock fixedClock() {
        return () -> FIXED_NOW;
    }

    /** 简单的 LiveData 取值包装。 */
    private static final class LiveDataValue<T> {

        private final T value;

        LiveDataValue(androidx.lifecycle.LiveData<T> liveData) {
            this.value = liveData.getValue();
        }

        T value() {
            return value;
        }
    }

    /** 下载设置替身。 */
    static final class FakeDownloadSettingsRepository implements DownloadSettingsRepository {

        long quotaBytes = DownloadSettings.DEFAULT_QUOTA_BYTES;
        boolean autoCleanupEnabled;
        int keepUnplayed = DownloadSettings.DEFAULT_KEEP_UNPLAYED;
        int deleteAfterDays = DownloadSettings.DEFAULT_DELETE_AFTER_DAYS;
        boolean wifiOnly = true;

        @Override
        public long getDownloadQuotaBytes() {
            return quotaBytes;
        }

        @Override
        public void setDownloadQuotaBytes(long bytes) {
            quotaBytes = bytes;
        }

        @Override
        public boolean isAutoCleanupEnabled() {
            return autoCleanupEnabled;
        }

        @Override
        public void setAutoCleanupEnabled(boolean enabled) {
            autoCleanupEnabled = enabled;
        }

        @Override
        public int getAutoCleanupKeepUnplayed() {
            return keepUnplayed;
        }

        @Override
        public void setAutoCleanupKeepUnplayed(int count) {
            keepUnplayed = count;
        }

        @Override
        public int getAutoCleanupDeleteAfterDays() {
            return deleteAfterDays;
        }

        @Override
        public void setAutoCleanupDeleteAfterDays(int days) {
            deleteAfterDays = days;
        }

        @Override
        public boolean isAutoDownloadWifiOnly() {
            return wifiOnly;
        }

        @Override
        public void setAutoDownloadWifiOnly(boolean wifiOnly) {
            this.wifiOnly = wifiOnly;
        }
    }

    /** 播放守卫替身。 */
    static final class FakeDownloadGuard implements DownloadGuard {

        long playing;

        @Override
        public boolean isCurrentlyPlaying(long episodeId) {
            return playing == episodeId;
        }

        @Override
        public void onLocalFileRemoved(long episodeId) {
            // 测试替身无需处理
        }
    }
}
