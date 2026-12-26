package com.localpodcast.feature.episodes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.parser.shownotes.ShownotesContent;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 剧集详情 ViewModel 单测：剧集信息、shownotes 清洗、时间戳跳转与收藏写入。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeDetailViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeEpisodeRepository repository;
    private EpisodeDetailViewModel viewModel;

    @Before
    public void setUp() {
        repository = new FakeEpisodeRepository();
        viewModel = new EpisodeDetailViewModel(repository, null, null, null, Runnable::run);
    }

    @Test
    public void episodeInformationIsExposed() {
        EpisodeItem item = repository.add(1L, 5L, "第 12 期", 1_700_000_000_000L);
        item.getEpisode().sizeBytes = 12_345_678L;
        item.getEpisode().durationMs = 1_200_000L;

        viewModel.load(1L);

        EpisodeDetailUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertEquals("第 12 期", state.getTitle());
        assertEquals(Long.valueOf(1_700_000_000_000L), state.getPublishedAt());
        assertEquals(Long.valueOf(1_200_000L), state.getDurationMs());
        assertEquals(Long.valueOf(12_345_678L), state.getSizeBytes());
        assertFalse(state.isFavorite());
        assertTrue(state.isPlayable());
        assertFalse(state.isMissing());
    }

    @Test
    public void shownotesAreSanitizedBeforeDisplay() {
        EpisodeItem item = repository.add(1L, 5L, "带脚本的剧集", 1_000L);
        item.getEpisode().contentHtml = "<p>正文</p><script>alert(1)</script>"
                + "<a href=\"javascript:x()\">危险</a>";

        viewModel.load(1L);

        ShownotesContent shownotes = viewModel.getState().getValue().getShownotes();
        assertNotNull(shownotes);
        assertFalse(shownotes.getHtml().contains("script"));
        assertFalse(shownotes.getHtml().contains("javascript:"));
        assertTrue(shownotes.getHtml().contains("正文"));
    }

    @Test
    public void descriptionIsUsedWhenContentHtmlIsMissing() {
        EpisodeItem item = repository.add(1L, 5L, "只有简介的剧集", 1_000L);
        item.getEpisode().description = "<p>简介内容</p>";

        viewModel.load(1L);

        ShownotesContent shownotes = viewModel.getState().getValue().getShownotes();
        assertNotNull(shownotes);
        assertTrue(shownotes.getHtml().contains("简介内容"));
    }

    @Test
    public void timestampLinkTriggersSeekRequest() {
        EpisodeItem item = repository.add(1L, 5L, "带时间戳的剧集", 1_000L);
        item.getEpisode().contentHtml = "<a href=\"https://example.com/ep\">00:12:30</a>";

        viewModel.load(1L);
        viewModel.onTimestampLink(750_000L);

        assertNotNull(viewModel.getSeekRequests().getValue());
        Long position = viewModel.getSeekRequests().getValue().consume();
        assertNotNull(position);
        assertEquals(Long.valueOf(750_000L), position);
    }

    @Test
    public void timestampLinksAreDetectedInShownotes() {
        EpisodeItem item = repository.add(1L, 5L, "带时间戳的剧集", 1_000L);
        item.getEpisode().contentHtml = "<a href=\"https://example.com/ep\">12:30</a>";

        viewModel.load(1L);

        ShownotesContent shownotes = viewModel.getState().getValue().getShownotes();
        assertNotNull(shownotes);
        assertEquals(1, shownotes.getTimestampLinks().size());
        assertEquals(750_000L, shownotes.getTimestampLinks().get(0).getPositionMs());
    }

    @Test
    public void togglingFavoriteWritesToTheRepository() {
        repository.add(1L, 5L, "剧集", 1_000L);

        viewModel.load(1L);
        viewModel.toggleFavorite();

        assertEquals(1, repository.favoriteUpdates.size());
        assertEquals(Long.valueOf(1L), repository.favoriteUpdates.get(0));
    }

    @Test
    public void missingEpisodeIsReported() {
        viewModel.load(999L);

        EpisodeDetailUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertTrue(state.isMissing());
        assertNull(state.getShownotes());
    }

    @Test
    public void resettingProgressClearsTheSavedPosition() {
        repository.add(1L, 5L, "剧集", 1_000L);
        FakeProgressRepository progressRepository = new FakeProgressRepository();
        EpisodeDetailViewModel viewModel = new EpisodeDetailViewModel(repository, null, null, null,
                Runnable::run, progressRepository);

        viewModel.load(1L);
        viewModel.resetProgress();

        assertEquals(1, progressRepository.resetEpisodeIds.size());
        assertEquals(Long.valueOf(1L), progressRepository.resetEpisodeIds.get(0));
    }

    @Test
    public void resettingProgressIsIgnoredWhenNoRepositoryIsAvailable() {
        repository.add(1L, 5L, "剧集", 1_000L);

        viewModel.load(1L);
        viewModel.resetProgress();

        assertTrue(viewModel.getState().getValue() != null);
    }

    @Test
    public void episodeWithoutShownotesHasEmptyContent() {
        EpisodeItem item = repository.add(1L, 5L, "没有说明的剧集", 1_000L);
        assertTrue(item.getEpisode().contentHtml == null);

        viewModel.load(1L);

        ShownotesContent shownotes = viewModel.getState().getValue().getShownotes();
        assertNotNull(shownotes);
        assertTrue(shownotes.isEmpty());
    }
}
