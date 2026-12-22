package com.localpodcast.feature.downloads;

import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadSettings;
import com.localpodcast.core.model.DownloadTaskItem;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 下载管理页 ViewModel：下载任务列表、空间占用与暂停/继续/取消/重试/删除操作。
 *
 * <p>任务状态来自 Room 的 LiveData，界面自动刷新；所有写操作在后台线程执行。
 */
@HiltViewModel
public class DownloadsViewModel extends ViewModel {

    private final DownloadRepository repository;
    private final DownloadService downloadService;
    private final DownloadSettingsRepository settingsRepository;
    private final DownloadGuard guard;
    private final TaskRunner taskRunner;
    private final Clock clock;

    private final MediatorLiveData<DownloadsUiState> state = new MediatorLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Long> refreshedAt = new MutableLiveData<>();
    private final MutableLiveData<DownloadFilter> filter =
            new MutableLiveData<>(DownloadFilter.ALL);

    private List<DownloadTaskItem> allTasks = Collections.emptyList();
    private volatile long usedBytes;
    private volatile long quotaBytes = DownloadSettings.DEFAULT_QUOTA_BYTES;

    @Inject
    public DownloadsViewModel(DownloadRepository repository, DownloadService downloadService,
                              DownloadSettingsRepository settingsRepository, DownloadGuard guard,
                              TaskRunner taskRunner, Clock clock) {
        this.repository = repository;
        this.downloadService = downloadService;
        this.settingsRepository = settingsRepository;
        this.guard = guard;
        this.taskRunner = taskRunner;
        this.clock = clock;
        this.refreshedAt.setValue(clock.nowMillis());

        state.addSource(repository.observeTasks(), tasks -> {
            allTasks = tasks == null ? Collections.emptyList() : tasks;
            rebuild();
        });
        state.addSource(repository.observeUsedBytes(), bytes -> {
            usedBytes = bytes == null ? 0L : bytes;
            rebuild();
        });
        state.addSource(filter, value -> rebuild());
        taskRunner.execute(() -> {
            long quota = settingsRepository.getDownloadQuotaBytes();
            quotaBytes = quota;
            rebuild();
        });
    }

    /** 界面状态。 */
    public LiveData<DownloadsUiState> getState() {
        return state;
    }

    /** 一次性提示消息。 */
    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<Long> getRefreshedAt() {
        return refreshedAt;
    }

    /** 当前筛选口径。 */
    public LiveData<DownloadFilter> getFilter() {
        return filter;
    }

    /** 切换筛选口径。 */
    public void selectFilter(DownloadFilter value) {
        if (value == null) {
            return;
        }
        filter.setValue(value);
    }

    /** 暂停下载。 */
    public void pause(long episodeId) {
        taskRunner.execute(() -> downloadService.pause(episodeId));
    }

    /** 继续下载。 */
    public void resume(long episodeId) {
        taskRunner.execute(() -> downloadService.resume(episodeId));
    }

    /** 取消下载（删除分片，状态回到未下载）。 */
    public void cancel(long episodeId) {
        taskRunner.execute(() -> downloadService.cancel(episodeId));
    }

    /** 重新下载失败的任务。 */
    public void retry(long episodeId) {
        taskRunner.execute(() -> downloadService.retry(episodeId));
    }

    /** 删除已完成的下载（删除本地文件）。 */
    public void delete(long episodeId) {
        taskRunner.execute(() -> downloadService.deleteDownload(episodeId));
    }

    /** 调整存储配额（调低后立即触发淘汰）。 */
    public void setQuotaBytes(long quotaBytes) {
        taskRunner.execute(() -> {
            downloadService.setQuotaBytes(quotaBytes);
            this.quotaBytes = settingsRepository.getDownloadQuotaBytes();
            rebuild();
        });
    }

    /** 指定剧集是否正在播放（删除前需要提示）。 */
    public boolean isCurrentlyPlaying(long episodeId) {
        return guard != null && guard.isCurrentlyPlaying(episodeId);
    }

    /** 重新读取配额。 */
    public void reloadQuota() {
        taskRunner.execute(() -> {
            quotaBytes = settingsRepository.getDownloadQuotaBytes();
            rebuild();
        });
    }

    /** 依据当前筛选重建界面状态。 */
    private void rebuild() {
        DownloadFilter current = filter.getValue();
        DownloadFilter effective = current == null ? DownloadFilter.ALL : current;
        List<DownloadTaskItem> filtered = new ArrayList<>();
        for (DownloadTaskItem task : allTasks) {
            if (effective.matches(task.getState())) {
                filtered.add(task);
            }
        }
        publishState(new DownloadsUiState(Boolean.TRUE.equals(loading.getValue()),
                Collections.unmodifiableList(filtered), usedBytes, quotaBytes));
    }

    /**
     * 发布界面状态。
     *
     * <p>状态可能在后台线程重建（读取配额、任务列表变化），此时必须用
     * {@code postValue} 发布：{@code setValue} 只允许在主线程调用，
     * 在后台线程调用会抛出异常并导致进程崩溃。
     */
    private void publishState(DownloadsUiState next) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            state.setValue(next);
        } else {
            state.postValue(next);
        }
    }
}
