package com.localpodcast.feature.notes;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.repository.NotesRepository;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;

/**
 * 标签管理 ViewModel 单测：空名称校验、重复提示与删除。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TagsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private NotesRepository repository;
    private TagsViewModel viewModel;

    @Before
    public void setUp() {
        repository = mock(NotesRepository.class);
        when(repository.observeAllTags())
                .thenReturn(new MutableLiveData<>(Collections.emptyList()));
        viewModel = new TagsViewModel(repository, Runnable::run);
    }

    @Test
    public void emptyNameRejectedWithMessage() {
        viewModel.createTag("   ", "#000000");
        Event<String> event = viewModel.getMessages().getValue();
        assertEquals(TagsViewModel.MSG_NAME_EMPTY, event.peek());
    }

    @Test
    public void createAndDeleteTagDelegate() {
        viewModel.createTag(" 重点 ", "#FF0000");
        verify(repository).createTag("重点", "#FF0000");

        viewModel.deleteTag(5L);
        verify(repository).deleteTag(5L);
        Event<String> event = viewModel.getMessages().getValue();
        assertEquals(TagsViewModel.MSG_DELETED, event.peek());
    }

    @Test
    public void renameToDuplicatePostsMessage() {
        org.mockito.Mockito.doThrow(new IllegalArgumentException("标签已存在"))
                .when(repository).renameTag(5L, "已有");
        viewModel.renameTag(5L, "已有");
        Event<String> event = viewModel.getMessages().getValue();
        assertEquals("标签已存在", event.peek());
    }
}
