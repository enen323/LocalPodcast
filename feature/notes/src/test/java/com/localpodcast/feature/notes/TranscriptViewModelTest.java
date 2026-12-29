package com.localpodcast.feature.notes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;
import com.localpodcast.core.playback.PlaybackController;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;

/**
 * 文字稿页 ViewModel 单测：缓存读取、失败提示、点击跳转与当前句高亮。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TranscriptViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private KnowledgeRepository knowledgeRepository;
    private EpisodeRepository episodeRepository;
    private PlaybackController playbackController;
    private MutableLiveData<java.util.List<SubtitleCue>> cuesLiveData;
    private TranscriptViewModel viewModel;

    @Before
    public void setUp() {
        knowledgeRepository = mock(KnowledgeRepository.class);
        episodeRepository = mock(EpisodeRepository.class);
        playbackController = mock(PlaybackController.class);
        cuesLiveData = new MutableLiveData<>(Arrays.asList(
                new SubtitleCue(0L, 2_000L, "第一句"),
                new SubtitleCue(2_000L, 4_000L, "第二句")));
        when(knowledgeRepository.observeTranscript(anyLong())).thenReturn(cuesLiveData);
        when(knowledgeRepository.hasTranscript(anyLong())).thenReturn(true);
        when(playbackController.getState()).thenReturn(new MutableLiveData<>(PlaybackState.empty()));
        viewModel = new TranscriptViewModel(knowledgeRepository, episodeRepository,
                playbackController, Runnable::run);
        viewModel.load(5L);
        viewModel.getCues().observeForever(value -> { });
        viewModel.getStatus().observeForever(value -> { });
        viewModel.getLoading().observeForever(value -> { });
    }

    @Test
    public void cachedTranscriptLoadsWithoutFetch() {
        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
        assertNull(viewModel.getStatus().getValue());
        verify(knowledgeRepository, never()).fetchRemoteTranscript(5L);
        assertEquals(2, viewModel.getCues().getValue().size());
    }

    @Test
    public void missingTranscriptUrlShowsUnavailable() {
        when(knowledgeRepository.hasTranscript(9L)).thenReturn(false);
        Episode episode = new Episode();
        episode.id = 9L;
        when(episodeRepository.findEpisodeById(9L)).thenReturn(episode);
        cuesLiveData.setValue(Collections.emptyList());
        viewModel.load(9L);
        assertEquals(TranscriptViewModel.MSG_UNAVAILABLE, viewModel.getStatus().getValue());
        verify(knowledgeRepository, never()).fetchRemoteTranscript(9L);
    }

    @Test
    public void remoteFailureShowsError() {
        when(knowledgeRepository.hasTranscript(5L)).thenReturn(false);
        Episode episode = new Episode();
        episode.id = 5L;
        episode.transcriptUrl = "https://example.com/a.vtt";
        when(episodeRepository.findEpisodeById(5L)).thenReturn(episode);
        when(knowledgeRepository.fetchRemoteTranscript(5L)).thenReturn(false);
        viewModel.load(5L);
        assertEquals(TranscriptViewModel.MSG_FETCH_FAILED, viewModel.getStatus().getValue());
    }

    @Test
    public void clickingCueSeeksWhenSameEpisodeOtherwisePlaysFromPosition() {
        SubtitleCue cue = new SubtitleCue(2_000L, 4_000L, "第二句");
        when(playbackController.getCurrentEpisodeId()).thenReturn(5L);
        viewModel.seekToCue(cue);
        verify(playbackController).seekTo(2_000L);

        when(playbackController.getCurrentEpisodeId()).thenReturn(99L);
        viewModel.seekToCue(cue);
        verify(playbackController).playNow(5L, 2_000L);
    }

    @Test
    public void updatePositionComputesCurrentCueIndex() {
        viewModel.updatePosition(0L);
        assertEquals(Integer.valueOf(0), viewModel.getCurrentIndex().getValue());
        viewModel.updatePosition(2_500L);
        assertEquals(Integer.valueOf(1), viewModel.getCurrentIndex().getValue());
        viewModel.updatePosition(10_000L);
        assertEquals(Integer.valueOf(1), viewModel.getCurrentIndex().getValue());
        cuesLiveData.setValue(Collections.emptyList());
        viewModel.updatePosition(1_000L);
        assertTrue(viewModel.getCurrentIndex().getValue() < 0);
    }
}
