package com.localpodcast.feature.episodes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 剧集详情 ViewModel 单测：剧集信息、知识卡片、收藏写入与剧集缺失状态。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeDetailViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private FakeEpisodeRepository repository;
    private FakeKnowledgeRepository knowledgeRepository;
    private EpisodeDetailViewModel viewModel;

    @Before
    public void setUp() {
        repository = new FakeEpisodeRepository();
        knowledgeRepository = new FakeKnowledgeRepository();
        viewModel = new EpisodeDetailViewModel(repository, null, null, null, Runnable::run,
                knowledgeRepository);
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
    public void knowledgeCardIsExposedForEpisode() {
        repository.add(1L, 5L, "第 12 期", 1_000L);
        KnowledgeCard card = new KnowledgeCard(1L, 5L, "第 12 期", "示例播客", "本期摘要",
                Arrays.asList("远程办公", "效率"), Collections.singletonList("张三"),
                Collections.singletonList("深度工作"),
                Collections.singletonList(new KnowledgeLink("示例", "https://example.com", 0L)),
                Collections.singletonList(new KnowledgeChapter("开场", 0L, 60_000L, "章节摘要",
                        Collections.emptyList())),
                1_000L, KnowledgeCard.SOURCE_TRANSCRIPT);
        knowledgeRepository.card = card;

        viewModel.load(1L);

        EpisodeDetailUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertEquals(card, state.getKnowledgeCard());
        assertEquals("本期摘要", state.getKnowledgeCard().getSummary());
        assertEquals(2, state.getKnowledgeCard().getKeywords().size());
        assertEquals(1, knowledgeRepository.generateRequests.size());
        assertEquals(Long.valueOf(1L), knowledgeRepository.generateRequests.get(0));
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
        assertNull(state.getKnowledgeCard());
        assertTrue(knowledgeRepository.generateRequests.isEmpty());
    }

    @Test
    public void episodeWithoutKnowledgeCardHasEmptyContent() {
        repository.add(1L, 5L, "没有卡片的剧集", 1_000L);

        viewModel.load(1L);

        assertNull(viewModel.getState().getValue().getKnowledgeCard());
    }
}
