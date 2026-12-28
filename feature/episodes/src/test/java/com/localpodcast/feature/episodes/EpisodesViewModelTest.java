package com.localpodcast.feature.episodes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

/**
 * 剧集列表 ViewModel 单测：分页加载、筛选重置、分类筛选、搜索防抖与收藏写入。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodesViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeEpisodeRepository repository;

    @Before
    public void setUp() {
        repository = new FakeEpisodeRepository();
        for (int i = 0; i < 55; i++) {
            repository.add(i + 1, 1L, "剧集-" + i, 1_000L + i);
        }
    }

    /** 激活状态数据流，使列表数据源开始推送。 */
    private <T extends PagedEpisodeViewModel> T activate(T viewModel) {
        viewModel.getUiState().observeForever(state -> {
        });
        return viewModel;
    }

    @Test
    public void firstPageLoadsTwentyEpisodes() {
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(repository, null, Runnable::run));

        EpisodeListUiState state = viewModel.getUiState().getValue();

        assertNotNull(state);
        assertEquals(20, state.getItems().size());
        assertEquals(55, state.getTotalCount());
        assertTrue(state.hasMore());
        assertFalse(state.isLoading());
    }

    @Test
    public void loadingMoreAppendsTheNextPageWithoutDuplicates() {
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(repository, null, Runnable::run));

        viewModel.loadNextPage();
        EpisodeListUiState state = viewModel.getUiState().getValue();

        assertNotNull(state);
        assertEquals(40, state.getItems().size());
        Set<Long> ids = new HashSet<>();
        for (EpisodeItem item : state.getItems()) {
            assertTrue("剧集重复出现", ids.add(item.getEpisodeId()));
        }
        assertTrue(state.hasMore());
    }

    @Test
    public void loadingAllPagesEndsWithFiftyFiveEpisodesAndNoMore() {
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(repository, null, Runnable::run));

        viewModel.loadNextPage();
        viewModel.loadNextPage();
        EpisodeListUiState state = viewModel.getUiState().getValue();

        assertNotNull(state);
        assertEquals(55, state.getItems().size());
        assertFalse(state.hasMore());
        assertFalse(state.isLoadingMore());
    }

    @Test
    public void loadingMoreIsIgnoredWhenEverythingIsLoaded() {
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(repository, null, Runnable::run));
        viewModel.loadNextPage();
        viewModel.loadNextPage();

        viewModel.loadNextPage();

        assertEquals(55, viewModel.getUiState().getValue().getItems().size());
    }

    @Test
    public void selectingFilterResetsPagination() {
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(repository, null, Runnable::run));
        viewModel.loadNextPage();
        assertEquals(40, viewModel.getUiState().getValue().getItems().size());

        viewModel.selectFilter(EpisodeFilter.UNPLAYED);

        EpisodeListUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(20, state.getItems().size());
    }

    @Test
    public void selectingCategoryRestrictsTheList() {
        repository.categories.put(1L, "科技");
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(repository, null, Runnable::run));

        viewModel.selectCategory("科技");

        EpisodeListUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(1, state.getItems().size());
    }

    @Test
    public void emptyListReportsEmptyState() {
        FakeEpisodeRepository empty = new FakeEpisodeRepository();
        EpisodesViewModel viewModel = activate(new EpisodesViewModel(empty, null, Runnable::run));

        EpisodeListUiState state = viewModel.getUiState().getValue();

        assertNotNull(state);
        assertTrue(state.isEmpty());
        assertEquals(EpisodeEmptyState.NO_EPISODES, state.getEmptyState());
    }

    @Test
    public void keywordIsAppliedOnlyAfterTheDebounceDelay() {
        SearchViewModel viewModel = activate(new SearchViewModel(repository, Runnable::run));

        viewModel.onKeywordChanged("剧集-1");
        assertNull("防抖时间未到不应发起查询", viewModel.getKeyword());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(299));
        assertNull(viewModel.getKeyword());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2));
        assertEquals("剧集-1", viewModel.getKeyword());
        assertEquals(11, viewModel.getUiState().getValue().getItems().size());
    }

    @Test
    public void onlyTheLastKeywordIsApplied() {
        SearchViewModel viewModel = activate(new SearchViewModel(repository, Runnable::run));

        viewModel.onKeywordChanged("剧集-1");
        viewModel.onKeywordChanged("剧集-2");
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));

        assertEquals("剧集-2", viewModel.getKeyword());
    }

    @Test
    public void clearingKeywordRestoresTheDefaultList() {
        SearchViewModel viewModel = activate(new SearchViewModel(repository, Runnable::run));
        viewModel.onKeywordChanged("剧集-1");
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
        assertEquals(11, viewModel.getUiState().getValue().getItems().size());

        viewModel.clearKeyword();

        assertNull(viewModel.getKeyword());
        assertEquals(20, viewModel.getUiState().getValue().getItems().size());
    }

    @Test
    public void favoritesPageOnlyShowsFavorites() {
        repository.favorite(2L);
        repository.favorite(5L);
        FavoritesViewModel viewModel = activate(new FavoritesViewModel(repository, Runnable::run));

        EpisodeListUiState state = viewModel.getUiState().getValue();

        assertNotNull(state);
        assertEquals(2, state.getItems().size());
    }

    @Test
    public void togglingFavoriteWritesToTheRepository() {
        repository.favorite(1L);
        FavoritesViewModel viewModel = activate(new FavoritesViewModel(repository, Runnable::run));
        EpisodeItem item = viewModel.getUiState().getValue().getItems().get(0);

        viewModel.toggleFavorite(item);

        assertEquals(1, repository.favoriteUpdates.size());
        assertEquals(item.getEpisodeId(), repository.favoriteUpdates.get(0).longValue());
    }

    @Test
    public void feedDetailViewModelLoadsOnlyItsFeed() {
        repository.add(100L, 2L, "其它播客剧集", 5_000L);
        FeedDetailViewModel viewModel = activate(new FeedDetailViewModel(repository, null, null, null, Runnable::run));

        viewModel.setFeedId(1L);

        EpisodeListUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(20, state.getItems().size());
        for (EpisodeItem item : state.getItems()) {
            assertEquals(1L, item.getEpisode().feedId);
        }
    }
}
