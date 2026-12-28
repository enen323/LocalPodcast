package com.localpodcast.feature.discover;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.download.NetworkAvailability;
import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.core.model.DiscoverResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.PodcastDirectory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 播客发现页 ViewModel：按分类按需查询在线目录，订阅时复用 {@link FeedRepository#subscribe(String)}。
 *
 * <p>目录结果仅保存在内存界面状态中，订阅前不会写入 Room；离线或关闭发现时不发起请求。
 */
@HiltViewModel
public class DiscoverViewModel extends ViewModel {

    /** 热门榜。 */
    public static final String CATEGORY_TOP = PodcastDirectory.CATEGORY_TOP;
    public static final String CATEGORY_TECHNOLOGY = "TECHNOLOGY";
    public static final String CATEGORY_NEWS = "NEWS";
    public static final String CATEGORY_COMEDY = "COMEDY";
    public static final String CATEGORY_BUSINESS = "BUSINESS";
    public static final String CATEGORY_EDUCATION = "EDUCATION";
    public static final String CATEGORY_HEALTH = "HEALTH";
    public static final String CATEGORY_SPORTS = "SPORTS";
    public static final String CATEGORY_ARTS = "ARTS";
    public static final String CATEGORY_SCIENCE = "SCIENCE";
    public static final String CATEGORY_HISTORY = "HISTORY";
    public static final String CATEGORY_MUSIC = "MUSIC";

    private static final int PAGE_SIZE = 25;

    private final PodcastDirectory directory;
    private final FeedRepository feedRepository;
    private final DiscoverSettingsRepository settings;
    private final NetworkAvailability networkAvailability;
    private final TaskRunner taskRunner;

    private final MutableLiveData<DiscoverUiState> uiState = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    private String selectedCategory = CATEGORY_TOP;
    private List<DiscoverItem> items = Collections.emptyList();
    private boolean loading;
    private String errorMessage;
    private DiscoverUiState.Availability availability = DiscoverUiState.Availability.AVAILABLE;
    private final Set<String> subscribedFeedUrls = new HashSet<>();
    private volatile int requestSequence;

    @Inject
    public DiscoverViewModel(PodcastDirectory directory, FeedRepository feedRepository,
                             DiscoverSettingsRepository settings,
                             NetworkAvailability networkAvailability,
                             TaskRunner taskRunner) {
        this.directory = directory;
        this.feedRepository = feedRepository;
        this.settings = settings;
        this.networkAvailability = networkAvailability;
        this.taskRunner = taskRunner;
        publishOnMain();
        loadCategory(CATEGORY_TOP);
    }

    public LiveData<DiscoverUiState> getUiState() {
        return uiState;
    }

    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 切换分类；同一分类已加载完成时不重复请求。 */
    public void selectCategory(String category) {
        String normalized = normalizeCategory(category);
        if (normalized.equals(selectedCategory)
                && (loading || (errorMessage == null
                && availability == DiscoverUiState.Availability.AVAILABLE))) {
            return;
        }
        loadCategory(normalized);
    }

    /** 下拉刷新当前分类。 */
    public void refresh() {
        loadCategory(selectedCategory);
    }

    /** 页面回到前台时重新评估开关与网络状态，状态恢复可用时补加载。 */
    public void refreshAvailability() {
        if (loading) {
            return;
        }
        boolean enabled = settings == null || settings.isDiscoverEnabled();
        boolean online = networkAvailability != null && networkAvailability.isConnected();
        if (!enabled) {
            invalidateRequests();
            loading = false;
            items = Collections.emptyList();
            errorMessage = null;
            availability = DiscoverUiState.Availability.DISABLED;
            publishOnMain();
            return;
        }
        if (!online) {
            invalidateRequests();
            loading = false;
            items = Collections.emptyList();
            errorMessage = null;
            availability = DiscoverUiState.Availability.OFFLINE;
            publishOnMain();
            return;
        }
        if (availability != DiscoverUiState.Availability.AVAILABLE
                || (items.isEmpty() && errorMessage == null)) {
            loadCategory(selectedCategory);
        }
    }

    private void loadCategory(String category) {
        String normalized = normalizeCategory(category);
        boolean sameCategory = normalized.equals(selectedCategory);
        selectedCategory = normalized;
        final int sequence = ++requestSequence;
        loading = true;
        errorMessage = null;
        if (!sameCategory) {
            items = Collections.emptyList();
        }
        publishOnMain();

        taskRunner.execute(() -> {
            if (sequence != requestSequence) {
                return;
            }
            if (settings != null && !settings.isDiscoverEnabled()) {
                applyUnavailable(sequence, DiscoverUiState.Availability.DISABLED);
                return;
            }
            if (networkAvailability == null || !networkAvailability.isConnected()) {
                applyUnavailable(sequence, DiscoverUiState.Availability.OFFLINE);
                return;
            }
            DiscoverResult result = directory == null
                    ? DiscoverResult.failed("目录不可用")
                    : directory.fetch(normalized, PAGE_SIZE);
            if (sequence != requestSequence) {
                return;
            }
            List<DiscoverItem> loaded = result == null || !result.isSuccess()
                    ? null : new ArrayList<>(result.getItems());
            String error = null;
            if (result == null || !result.isSuccess()) {
                String message = result == null ? null : result.getMessage();
                error = message == null || message.trim().isEmpty() ? "加载失败，请稍后重试" : message;
            }
            if (loaded != null) {
                items = loaded;
            } else if (!sameCategory) {
                items = Collections.emptyList();
            }
            loading = false;
            errorMessage = error;
            availability = DiscoverUiState.Availability.AVAILABLE;
            publishFromBackground();
            if (error != null) {
                messages.postValue(new Event<>(error));
            }
        });
    }

    private void applyUnavailable(int sequence, DiscoverUiState.Availability target) {
        if (sequence != requestSequence) {
            return;
        }
        loading = false;
        items = Collections.emptyList();
        errorMessage = null;
        availability = target;
        publishFromBackground();
    }

    /** 订阅目录条目：仅在此处把节目写入本地订阅库。 */
    public void subscribe(DiscoverItem item) {
        if (item == null || !item.hasFeedUrl()) {
            messages.setValue(new Event<>("订阅地址无效"));
            return;
        }
        final String feedUrl = item.getFeedUrl().trim();
        taskRunner.execute(() -> {
            SubscriptionResult result = feedRepository.subscribe(feedUrl);
            if (result == null) {
                messages.postValue(new Event<>("订阅失败：请稍后重试"));
                return;
            }
            switch (result.getStatus()) {
                case SUBSCRIBED:
                    markSubscribed(feedUrl);
                    messages.postValue(new Event<>("订阅成功"));
                    break;
                case DUPLICATE:
                    markSubscribed(feedUrl);
                    messages.postValue(new Event<>("该订阅已存在"));
                    break;
                case INVALID_URL:
                    messages.postValue(new Event<>(result.getMessage() == null
                            ? "订阅地址无效" : result.getMessage()));
                    break;
                default:
                    String reason = result.getMessage() == null ? "请稍后重试" : result.getMessage();
                    messages.postValue(new Event<>("订阅失败：" + reason));
                    break;
            }
            publishFromBackground();
        });
    }

    private synchronized void markSubscribed(String feedUrl) {
        subscribedFeedUrls.add(feedUrl);
    }

    private synchronized Set<String> snapshotSubscribed() {
        return new HashSet<>(subscribedFeedUrls);
    }

    private void invalidateRequests() {
        requestSequence++;
    }

    private void publishOnMain() {
        uiState.setValue(buildState());
    }

    private void publishFromBackground() {
        uiState.postValue(buildState());
    }

    private DiscoverUiState buildState() {
        return new DiscoverUiState(selectedCategory, items, loading, errorMessage,
                availability, snapshotSubscribed());
    }

    private static String normalizeCategory(String category) {
        if (category == null) {
            return CATEGORY_TOP;
        }
        String trimmed = category.trim();
        return trimmed.isEmpty() ? CATEGORY_TOP : trimmed;
    }
}
