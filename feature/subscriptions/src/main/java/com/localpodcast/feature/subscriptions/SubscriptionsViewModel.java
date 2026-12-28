package com.localpodcast.feature.subscriptions;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.file.OpmlFileStore;
import com.localpodcast.core.download.DownloadWorkCanceller;
import com.localpodcast.core.download.NetworkAvailability;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.OpmlExportResult;
import com.localpodcast.core.model.OpmlImportResult;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.OpmlRepository;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 订阅首页 ViewModel。
 *
 * <p>只读地暴露不可变界面状态；添加、取消订阅、刷新与 OPML 导入导出都在后台线程执行，
 * 结果通过一次性事件回传。
 */
@HiltViewModel
public class SubscriptionsViewModel extends ViewModel {

    private final FeedRepository feedRepository;
    private final OpmlRepository opmlRepository;
    private final OpmlFileStore fileStore;
    private final DownloadWorkCanceller workCanceller;
    private final DiscoverSettingsRepository discoverSettings;
    private final NetworkAvailability networkAvailability;
    private final TaskRunner taskRunner;

    private final MediatorLiveData<SubscriptionsUiState> uiState = new MediatorLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<OpmlExportOutcome>> exportResults = new MutableLiveData<>();

    private List<FeedSummary> feeds = Collections.emptyList();
    private List<Category> categories = Collections.emptyList();
    private String selectedCategory;
    private boolean refreshing;
    private String errorMessage;
    private boolean discoverAvailable;

    @Inject
    public SubscriptionsViewModel(FeedRepository feedRepository, OpmlRepository opmlRepository,
                                  OpmlFileStore fileStore, DownloadWorkCanceller workCanceller,
                                  DiscoverSettingsRepository discoverSettings,
                                  NetworkAvailability networkAvailability,
                                  TaskRunner taskRunner) {
        this.feedRepository = feedRepository;
        this.opmlRepository = opmlRepository;
        this.fileStore = fileStore;
        this.workCanceller = workCanceller;
        this.discoverSettings = discoverSettings;
        this.networkAvailability = networkAvailability;
        this.taskRunner = taskRunner;

        uiState.setValue(new SubscriptionsUiState(feeds, feeds, categories, null, false, null, false));
        refreshDiscoverAvailability();
        uiState.addSource(feedRepository.observeFeedSummaries(), summaries -> {
            feeds = summaries == null ? Collections.emptyList() : summaries;
            publish();
        });
        uiState.addSource(feedRepository.observeCategories(), items -> {
            categories = items == null ? Collections.emptyList() : items;
            publish();
        });
    }

    /** 订阅首页界面状态。 */
    public LiveData<SubscriptionsUiState> getUiState() {
        return uiState;
    }

    /** 一次性提示消息。 */
    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** OPML 导出完成事件。 */
    public LiveData<Event<OpmlExportOutcome>> getExportResults() {
        return exportResults;
    }

    /**
     * 选择分类筛选；传入 null 表示全部。
     */
    public void selectCategory(String category) {
        selectedCategory = category == null || category.trim().isEmpty() ? null : category;
        publish();
    }

    /**
     * 添加订阅：校验地址 → 抓取解析 → 写入本地。
     */
    public void addSubscription(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            messages.setValue(new Event<>("订阅地址不能为空"));
            return;
        }
        taskRunner.execute(() -> {
            SubscriptionResult result = feedRepository.subscribe(rawUrl);
            switch (result.getStatus()) {
                case SUBSCRIBED:
                    messages.postValue(new Event<>("订阅成功"));
                    break;
                case DUPLICATE:
                    messages.postValue(new Event<>("该订阅已存在"));
                    break;
                case INVALID_URL:
                    messages.postValue(new Event<>(result.getMessage()));
                    break;
                default:
                    messages.postValue(new Event<>("添加失败：" + result.getMessage()));
                    break;
            }
        });
    }

    /**
     * 取消订阅：先取消相关下载任务，再级联删除订阅与已下载文件。
     */
    public void unsubscribe(long feedId) {
        taskRunner.execute(() -> {
            List<Long> episodeIds = feedRepository.getEpisodeIds(feedId);
            workCanceller.cancelEpisodeDownloads(episodeIds);
            boolean removed = feedRepository.unsubscribe(feedId);
            messages.postValue(new Event<>(removed ? "已取消订阅" : "取消订阅失败"));
        });
    }

    /**
     * 刷新全部订阅。
     */
    public void refreshAll() {
        if (refreshing) {
            return;
        }
        refreshing = true;
        errorMessage = null;
        publish();
        taskRunner.execute(() -> {
            RefreshResult result = feedRepository.refreshAll();
            refreshing = false;
            if (result != null && result.isFailed()) {
                errorMessage = result.getMessage() == null ? "刷新失败，请重试" : result.getMessage();
            } else if (result != null && result.getSwitchedSourceUrl() != null) {
                messages.postValue(new Event<>("已切换到备用源"));
            }
            publishFromBackground();
        });
    }

    /**
     * 刷新单个订阅；失败时提示并保留旧数据。
     */
    public void refreshFeed(long feedId) {
        taskRunner.execute(() -> {
            RefreshResult result = feedRepository.refreshFeed(feedId);
            if (result != null && result.isFailed()) {
                messages.postValue(new Event<>("刷新失败：" + result.getMessage()));
            } else if (result != null && result.getSwitchedSourceUrl() != null) {
                messages.postValue(new Event<>("已切换到备用源"));
            }
        });
    }

    /**
     * 导入 OPML 文件。
     */
    public void importOpml(Uri uri) {
        taskRunner.execute(() -> {
            String xml;
            try {
                xml = fileStore.readText(uri);
            } catch (IOException e) {
                messages.postValue(new Event<>("读取文件失败：" + e.getMessage()));
                return;
            }
            OpmlImportResult result = opmlRepository.importOpml(xml);
            if (result == null || !result.isSuccess()) {
                String reason = result == null ? "导入失败" : result.getErrorMessage();
                messages.postValue(new Event<>("导入失败：" + reason));
                return;
            }
            messages.postValue(new Event<>("导入完成：新增 " + result.getImportedCount()
                    + "，重复跳过 " + result.getDuplicateCount() + "，失败 " + result.getFailedCount()));
        });
    }

    /**
     * 导出 OPML 文件到 cache 目录。
     */
    public void exportOpml() {
        taskRunner.execute(() -> {
            OpmlExportResult result = opmlRepository.exportOpml();
            File file;
            try {
                file = fileStore.writeExport(result.getXml());
            } catch (IOException e) {
                messages.postValue(new Event<>("导出失败：" + e.getMessage()));
                return;
            }
            exportResults.postValue(new Event<>(new OpmlExportOutcome(file, result.getFeedCount())));
        });
    }

    /** 观察自定义分类定义。 */
    public LiveData<List<String>> observeCustomCategories() {
        return feedRepository.observeCustomCategories();
    }

    /** 新建自定义分类。 */
    public void createCustomCategory(String name) {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty()) {
            return;
        }
        taskRunner.execute(() -> {
            feedRepository.createCustomCategory(normalized);
            messages.postValue(new Event<>("已新建分类：" + normalized));
        });
    }

    /** 重命名自定义分类（冲突时合并）。 */
    public void renameCustomCategory(String oldName, String newName) {
        String normalized = newName == null ? "" : newName.trim();
        if (normalized.isEmpty()) {
            return;
        }
        taskRunner.execute(() -> {
            feedRepository.renameCustomCategory(oldName, normalized);
            messages.postValue(new Event<>("已重命名分类"));
        });
    }

    /** 删除自定义分类（源分类不受影响）。 */
    public void deleteCustomCategory(String name) {
        taskRunner.execute(() -> {
            feedRepository.deleteCustomCategory(name);
            messages.postValue(new Event<>("已删除分类：" + name));
        });
    }

    /** 调整自定义分类排序；direction 为 -1 上移、+1 下移。 */
    public void moveCustomCategory(String name, int direction) {
        taskRunner.execute(() -> feedRepository.moveCustomCategory(name, direction));
    }

    /**
     * 重新评估发现入口可见性：总开关开启且当前有网络时才显示入口。
     */
    public void refreshDiscoverAvailability() {
        taskRunner.execute(() -> {
            boolean available = discoverSettings != null && networkAvailability != null
                    && discoverSettings.isDiscoverEnabled() && networkAvailability.isConnected();
            discoverAvailable = available;
            publishFromBackground();
        });
    }

    private void publish() {
        uiState.setValue(new SubscriptionsUiState(feeds, filterByCategory(feeds, selectedCategory),
                categories, selectedCategory, refreshing, errorMessage, discoverAvailable));
    }

    private void publishFromBackground() {
        uiState.postValue(new SubscriptionsUiState(feeds, filterByCategory(feeds, selectedCategory),
                categories, selectedCategory, refreshing, errorMessage, discoverAvailable));
    }

    /** 按分类过滤订阅；“未分类”表示没有分类的订阅。 */
    private static List<FeedSummary> filterByCategory(List<FeedSummary> source, String category) {
        if (category == null || source == null || source.isEmpty()) {
            return source == null ? Collections.emptyList() : source;
        }
        List<FeedSummary> result = new ArrayList<>();
        for (FeedSummary summary : source) {
            List<String> names = summary.getFeed().categories;
            if (Category.UNCLASSIFIED.equals(category)) {
                if (names.isEmpty()) {
                    result.add(summary);
                }
            } else if (names.contains(category)) {
                result.add(summary);
            }
        }
        return result;
    }
}
