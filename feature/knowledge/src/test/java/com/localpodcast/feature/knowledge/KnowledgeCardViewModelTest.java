package com.localpodcast.feature.knowledge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.repository.KnowledgeRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Collections;

public class KnowledgeCardViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private KnowledgeRepository knowledgeRepository;
    private KnowledgeCardViewModel viewModel;

    @Before
    public void setUp() {
        knowledgeRepository = mock(KnowledgeRepository.class);
        viewModel = new KnowledgeCardViewModel(knowledgeRepository, Runnable::run, null);
    }

    @Test
    public void loadsCardAndEmitsChapterSeekRequest() {
        KnowledgeChapter chapter = new KnowledgeChapter("远程办公 · 团队协作",
                120_000L, 300_000L, "讨论异步沟通", Collections.singletonList("远程办公"));
        KnowledgeCard card = new KnowledgeCard(7L, 2L, "远程办公特辑", "科技播客",
                "本期摘要", Collections.singletonList("远程办公"),
                Collections.singletonList("王芳"), Collections.singletonList("深度工作"),
                Collections.emptyList(), Collections.singletonList(chapter), 1_000L,
                KnowledgeCard.SOURCE_TRANSCRIPT);
        when(knowledgeRepository.generateCard(7L, false)).thenReturn(card);

        viewModel.load(7L, false);
        KnowledgeCard loaded = viewModel.getCard().getValue();
        assertNotNull(loaded);
        assertEquals(7L, loaded.getEpisodeId());
        assertEquals(1, loaded.getChapters().size());

        viewModel.onChapterClicked(chapter);
        Event<Long> event = viewModel.getSeekRequests().getValue();
        assertNotNull(event);
        assertEquals(Long.valueOf(120_000L), event.consume());
    }

    @Test
    public void forceRefreshDelegatesToRepository() {
        viewModel.load(9L, true);
        verify(knowledgeRepository).generateCard(9L, true);
    }
}
