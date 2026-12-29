package com.localpodcast.feature.notes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.common.file.NoteImageStore;
import com.localpodcast.core.model.Clip;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeNote;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.NotesRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * 笔记与收藏页 ViewModel 单测：书签、笔记、片段校验、图片异常与节目关联消息。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeNotesViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private NotesRepository notesRepository;
    private EpisodeRepository episodeRepository;
    private NoteImageStore imageStore;
    private EpisodeNotesViewModel viewModel;

    @Before
    public void setUp() {
        notesRepository = mock(NotesRepository.class);
        episodeRepository = mock(EpisodeRepository.class);
        imageStore = mock(NoteImageStore.class);
        when(notesRepository.observeAllTags()).thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(notesRepository.observeNote(anyLong())).thenReturn(new MutableLiveData<>(null));
        when(notesRepository.observeBookmarks(anyLong()))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(notesRepository.observeTagsForNote(anyLong()))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(notesRepository.observeTagsForEpisode(anyLong()))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(notesRepository.observeClips(anyLong()))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(notesRepository.observeImages(anyLong()))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(notesRepository.observeRelations(anyLong()))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        when(episodeRepository.observeAllEpisodes(200, 0))
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        viewModel = new EpisodeNotesViewModel(notesRepository, episodeRepository, imageStore,
                Runnable::run);
        viewModel.init(42L);
    }

    @Test
    public void saveNoteDelegatesAndPostsMessage() {
        viewModel.saveNote("本期收获");
        verify(notesRepository).saveNote(42L, "本期收获");
        Event<String> event = viewModel.getMessages().getValue();
        assertNotNull(event);
        assertEquals(EpisodeNotesViewModel.MSG_NOTE_SAVED, event.peek());
    }

    @Test
    public void bookmarkAndClipOperationsDelegate() {
        viewModel.addBookmark(12_000L, "标题", "备注");
        verify(notesRepository).addBookmark(42L, 12_000L, "标题", "备注");

        viewModel.deleteBookmark(7L);
        verify(notesRepository).deleteBookmark(7L);

        viewModel.addClip(1_000L, 5_000L, "片段", "说明");
        verify(notesRepository).addClip(42L, 1_000L, 5_000L, "片段", "说明");

        viewModel.deleteClip(3L);
        verify(notesRepository).deleteClip(3L);
    }

    @Test
    public void invalidClipPostsErrorMessage() {
        doThrow(new IllegalArgumentException("片段开始时间必须早于结束时间"))
                .when(notesRepository).addClip(42L, 5_000L, 1_000L, "", "");
        viewModel.addClip(5_000L, 1_000L, "", "");
        Event<String> event = viewModel.getMessages().getValue();
        assertNotNull(event);
        assertEquals(EpisodeNotesViewModel.MSG_CLIP_INVALID, event.peek());
    }

    @Test
    public void tagsAndRelationsDelegate() {
        viewModel.addNoteTag(1L);
        viewModel.removeNoteTag(1L);
        viewModel.addEpisodeTag(2L);
        viewModel.removeEpisodeTag(2L);
        verify(notesRepository).assignTagToNote(42L, 1L);
        verify(notesRepository).removeTagFromNote(42L, 1L);
        verify(notesRepository).assignTagToEpisode(42L, 2L);
        verify(notesRepository).removeTagFromEpisode(42L, 2L);

        viewModel.addRelation(99L, "相关");
        verify(notesRepository).addRelation(42L, 99L, "相关");
        viewModel.deleteRelation(8L);
        verify(notesRepository).deleteRelation(8L);
    }

    @Test
    public void duplicateRelationPostsFailureMessage() {
        doThrow(new IllegalArgumentException("已存在相同关联"))
                .when(notesRepository).addRelation(42L, 99L, "相关");
        viewModel.addRelation(99L, "相关");
        Event<String> event = viewModel.getMessages().getValue();
        assertNotNull(event);
        assertEquals("已存在相同关联", event.peek());
    }

    @Test
    public void imageImportFailurePostsMessage() throws Exception {
        when(imageStore.importImage(any(), any())).thenThrow(new IOException("坏图"));
        viewModel.addImage(null, "image/jpeg");
        Event<String> event = viewModel.getMessages().getValue();
        assertNotNull(event);
        assertEquals(EpisodeNotesViewModel.MSG_IMAGE_FAILED, event.peek());
    }
}
