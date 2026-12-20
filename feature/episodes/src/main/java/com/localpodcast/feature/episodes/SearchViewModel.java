package com.localpodcast.feature.episodes;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.repository.EpisodeRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 搜索页 ViewModel：输入防抖 300 毫秒后按关键词查询，结果支持分页。
 */
@HiltViewModel
public class SearchViewModel extends PagedEpisodeViewModel {

    private final EpisodeRepository repository;
    private final SearchDebouncer debouncer;
    private String keyword;

    @Inject
    public SearchViewModel(EpisodeRepository repository, TaskRunner taskRunner) {
        super(repository, taskRunner, EpisodeQuery.builder().build());
        this.repository = repository;
        this.debouncer = new SearchDebouncer();
    }

    /**
     * 收藏 / 取消收藏；写入后列表自动刷新。
     */
    public void toggleFavorite(EpisodeItem item) {
        if (item == null) {
            return;
        }
        long episodeId = item.getEpisodeId();
        boolean favorite = !item.isFavorite();
        taskRunner.execute(() -> repository.setFavorite(episodeId, favorite));
    }

    /**
     * 关键词变化：防抖后执行查询。
     */
    public void onKeywordChanged(String text) {
        debouncer.schedule(() -> applyKeyword(text));
    }

    /**
     * 清空关键词并恢复默认列表。
     */
    public void clearKeyword() {
        debouncer.cancel();
        applyKeyword(null);
    }

    /** 当前关键词。 */
    public String getKeyword() {
        return keyword;
    }

    /**
     * 立即应用关键词（供测试与程序化调用）。
     */
    protected void applyKeyword(String text) {
        String trimmed = text == null ? "" : text.trim();
        keyword = trimmed.isEmpty() ? null : trimmed;
        setKeyword(keyword);
    }

    @Override
    protected EpisodeEmptyState getEmptyState() {
        return EpisodeEmptyState.NO_RESULTS;
    }
}
