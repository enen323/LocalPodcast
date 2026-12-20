package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 剧集列表 ViewModel 基类：统一处理分页、筛选与列表状态。
 *
 * <p>每页 20 条；首屏加载第一页，滚动到底追加下一页；筛选或关键词变化会重置分页。
 */
public abstract class PagedEpisodeViewModel extends ViewModel {

    /** 每页剧集数量。 */
    protected static final int PAGE_SIZE = EpisodeQuery.PAGE_SIZE;

    private final EpisodeRepository repository;
    protected final TaskRunner taskRunner;
    private final MutableLiveData<EpisodeQuery> pageQuery = new MutableLiveData<>();
    private final MutableLiveData<EpisodeQuery> baseQuery = new MutableLiveData<>();
    private final MediatorLiveData<EpisodeListUiState> uiState = new MediatorLiveData<>();
    private final Map<Long, EpisodeItem> merged = new LinkedHashMap<>();

    private EpisodeQuery template;
    private boolean loading = true;
    private boolean loadingMore;
    private int total;

    protected PagedEpisodeViewModel(EpisodeRepository repository, TaskRunner taskRunner,
                                    EpisodeQuery initialQuery) {
        this.repository = repository;
        this.taskRunner = taskRunner;
        this.template = initialQuery;
        uiState.setValue(new EpisodeListUiState(new ArrayList<>(), true, false, false, 0,
                getEmptyState()));
        LiveData<List<EpisodeItem>> pageItems = Transformations.switchMap(pageQuery,
                query -> repository.observeEpisodeItems(query));
        LiveData<Integer> count = Transformations.switchMap(baseQuery,
                query -> repository.observeEpisodeCount(query));
        uiState.addSource(pageItems, items -> {
            merge(items);
            loading = false;
            loadingMore = false;
            publish();
        });
        uiState.addSource(count, value -> {
            total = value == null ? 0 : value;
            publish();
        });
        if (initialQuery != null) {
            baseQuery.setValue(initialQuery);
            pageQuery.setValue(initialQuery.withPage(0, PAGE_SIZE));
        }
    }

    /** 剧集列表界面状态。 */
    public LiveData<EpisodeListUiState> getUiState() {
        return uiState;
    }

    /** 当前筛选条件（不含分页）。 */
    protected EpisodeQuery getTemplate() {
        return template;
    }

    /** 当前筛选口径。 */
    protected EpisodeFilter getFilter() {
        return template == null ? EpisodeFilter.ALL : template.getFilter();
    }

    /**
     * 应用新的查询条件并重置分页。
     */
    protected void applyQuery(EpisodeQuery newTemplate) {
        this.template = newTemplate;
        merged.clear();
        loading = true;
        loadingMore = false;
        publish();
        baseQuery.setValue(newTemplate);
        pageQuery.setValue(newTemplate.withPage(0, PAGE_SIZE));
    }

    /** 切换筛选口径。 */
    protected void setFilter(EpisodeFilter filter) {
        applyQuery(template.withFilter(filter));
    }

    /** 切换分类筛选。 */
    protected void setCategory(String category) {
        applyQuery(template.withCategory(category));
    }

    /** 设置搜索关键词。 */
    protected void setKeyword(String keyword) {
        applyQuery(template.withKeyword(keyword));
    }

    /** 重新加载第一页。 */
    public void refresh() {
        if (template != null) {
            applyQuery(template);
        }
    }

    /**
     * 加载下一页；没有更多数据或正在加载时忽略。
     */
    public void loadNextPage() {
        if (loading || loadingMore || template == null) {
            return;
        }
        if (merged.size() >= total) {
            return;
        }
        loadingMore = true;
        publish();
        pageQuery.setValue(template.withPage(merged.size(), PAGE_SIZE));
    }

    /** 当前是否还有更多剧集。 */
    public boolean hasMore() {
        return merged.size() < total;
    }

    /** 已加载的剧集数量。 */
    public int getLoadedCount() {
        return merged.size();
    }

    /** 满足当前条件的剧集总数。 */
    public int getTotalCount() {
        return total;
    }

    /** 空状态类型。 */
    protected abstract EpisodeEmptyState getEmptyState();

    private void merge(List<EpisodeItem> items) {
        if (items == null) {
            return;
        }
        for (EpisodeItem item : items) {
            merged.put(item.getEpisodeId(), item);
        }
    }

    private void publish() {
        List<EpisodeItem> items = new ArrayList<>(merged.values());
        EpisodeEmptyState emptyState = items.isEmpty() ? getEmptyState() : EpisodeEmptyState.NONE;
        uiState.setValue(new EpisodeListUiState(items, loading, loadingMore,
                merged.size() < total, total, emptyState));
    }
}
