package com.localpodcast.feature.notes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.Tag;
import com.localpodcast.core.model.repository.NotesRepository;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 标签管理 ViewModel：标签增删改查。
 */
@HiltViewModel
public class TagsViewModel extends ViewModel {

    /** 空名称提示。 */
    public static final String MSG_NAME_EMPTY = "标签名称不能为空";
    /** 重名提示。 */
    public static final String MSG_DUPLICATE = "标签已存在";
    /** 删除提示。 */
    public static final String MSG_DELETED = "标签已删除";

    private final NotesRepository repository;
    private final TaskRunner taskRunner;
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    @Inject
    public TagsViewModel(NotesRepository repository, TaskRunner taskRunner) {
        this.repository = repository;
        this.taskRunner = taskRunner;
    }

    public LiveData<List<Tag>> getTags() {
        return repository.observeAllTags();
    }

    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 新建标签；名称非法或重复时给出提示。 */
    public void createTag(String name, String color) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            messages.setValue(new Event<>(MSG_NAME_EMPTY));
            return;
        }
        taskRunner.execute(() -> {
            try {
                repository.createTag(trimmed, color);
            } catch (IllegalArgumentException e) {
                messages.postValue(new Event<>(e.getMessage() == null
                        ? MSG_DUPLICATE : e.getMessage()));
            }
        });
    }

    /** 重命名标签。 */
    public void renameTag(long tagId, String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            messages.setValue(new Event<>(MSG_NAME_EMPTY));
            return;
        }
        taskRunner.execute(() -> {
            try {
                repository.renameTag(tagId, trimmed);
            } catch (IllegalArgumentException e) {
                messages.postValue(new Event<>(e.getMessage() == null
                        ? MSG_DUPLICATE : e.getMessage()));
            }
        });
    }

    /** 删除标签。 */
    public void deleteTag(long tagId) {
        taskRunner.execute(() -> {
            repository.deleteTag(tagId);
            messages.postValue(new Event<>(MSG_DELETED));
        });
    }
}
