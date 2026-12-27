package com.localpodcast.feature.knowledge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;

public class KnowledgeAskViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private KnowledgeRepository knowledgeRepository;
    private KnowledgeAskViewModel viewModel;

    @Before
    public void setUp() {
        knowledgeRepository = mock(KnowledgeRepository.class);
        when(knowledgeRepository.countIndexedEpisodes()).thenReturn(2);
        viewModel = new KnowledgeAskViewModel(knowledgeRepository,
                mock(EpisodeRepository.class), Runnable::run, null);
    }

    @Test
    public void askPublishesAnswerWithTimestampAndSeekRequest() {
        AnswerCitation citation = new AnswerCitation(42L, "远程办公特辑", "科技播客",
                90_000L, 102_000L, "《深度工作》对我影响很大", 3.0d);
        when(knowledgeRepository.ask(anyString(), anyLong())).thenReturn(
                new AnswerResult("这期讲了哪些书？", "本期提到的书：《深度工作》",
                        Collections.singletonList(citation), true, 42L));

        viewModel.load(42L);
        viewModel.ask("这期讲了哪些书？", false);

        KnowledgeAskUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertTrue(state.getAnswer().contains("深度工作"));
        assertEquals(1, state.getCitations().size());
        assertEquals(2, state.getIndexedCount());
        assertEquals(42L, state.getScopeEpisodeId());

        viewModel.onCitationClicked(citation);
        Event<AnswerCitation> event = viewModel.getSeekRequests().getValue();
        assertNotNull(event);
        AnswerCitation consumed = event.consume();
        assertNotNull(consumed);
        assertEquals(42L, consumed.getEpisodeId());
        assertEquals(90_000L, consumed.getStartMs());
    }

    @Test
    public void libraryScopePassesZeroEpisodeId() {
        when(knowledgeRepository.ask("总结", 0L)).thenReturn(
                new AnswerResult("总结", "摘要", Collections.emptyList(), false, 0L));
        viewModel.load(0L);
        viewModel.ask("总结", true);
        KnowledgeAskUiState state = viewModel.getState().getValue();
        assertNotNull(state);
        assertEquals(0L, state.getScopeEpisodeId());
    }
}
