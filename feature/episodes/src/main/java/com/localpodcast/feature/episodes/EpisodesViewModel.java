package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 全部剧集页 ViewModel：跨订阅浏览，支持分类与状态筛选。
 */
@HiltViewModel
public class EpisodesViewModel extends PagedEpisodeViewModel {

    private final EpisodeRepository repository;
    private final FeedRepository feedRepository;
    private String category;

    @Inject
    public EpisodesViewModel(EpisodeRepository repository, FeedRepository feedRepository,
                             TaskRunner taskRunner) {
        super(repository, taskRunner, EpisodeQuery.builder().build());
        this.repository = repository;
        this.feedRepository = feedRepository;
    }

    /** 已订阅的分类及数量。 */
    public LiveData<List<Category>> getCategories() {
        return feedRepository.observeCategories();
    }

    /** 选择分类筛选；null 表示全部。 */
    public void selectCategory(String category) {
        this.category = category;
        setCategory(category);
    }

    /** 当前选中的分类。 */
    public String getSelectedCategory() {
        return category;
    }

    /** 切换筛选口径。 */
    public void selectFilter(EpisodeFilter filter) {
        setFilter(filter);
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

    @Override
    protected EpisodeEmptyState getEmptyState() {
        if (category != null) {
            return EpisodeEmptyState.NO_CATEGORY;
        }
        return EpisodeEmptyState.NO_EPISODES;
    }
}
