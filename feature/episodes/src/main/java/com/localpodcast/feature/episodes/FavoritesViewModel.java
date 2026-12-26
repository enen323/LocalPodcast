package com.localpodcast.feature.episodes;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.repository.EpisodeRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 收藏页 ViewModel：按发布时间倒序展示全部收藏剧集。
 */
@HiltViewModel
public class FavoritesViewModel extends PagedEpisodeViewModel {

    private final EpisodeRepository repository;

    @Inject
    public FavoritesViewModel(EpisodeRepository repository, TaskRunner taskRunner) {
        super(repository, taskRunner, EpisodeQuery.builder().filter(EpisodeFilter.FAVORITE).build());
        this.repository = repository;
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
        return EpisodeEmptyState.NO_FAVORITES;
    }
}
