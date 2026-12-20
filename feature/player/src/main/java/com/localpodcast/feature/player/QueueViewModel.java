package com.localpodcast.feature.player;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.playback.PlaybackController;

import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 队列页 ViewModel。
 *
 * <p>队列内容来自播放核心（持久化在 Room），排序、移除与清空都经播放核心下发，
 * 保证队列页与播放服务看到同一份队列。
 */
@HiltViewModel
public class QueueViewModel extends ViewModel {

    private final PlaybackController controller;
    private final MediatorLiveData<QueueUiState> state = new MediatorLiveData<>();

    private List<QueueEntry> entries = Collections.emptyList();
    private long currentEpisodeId;

    @Inject
    public QueueViewModel(PlaybackController controller) {
        this.controller = controller;
        state.addSource(controller.getQueue(), value -> {
            entries = value == null ? Collections.emptyList() : value;
            publish();
        });
        state.addSource(controller.getState(), value -> {
            PlaybackState playback = value == null ? PlaybackState.empty() : value;
            currentEpisodeId = playback.getEpisodeId();
            publish();
        });
    }

    /** 队列界面状态。 */
    public LiveData<QueueUiState> getState() {
        return state;
    }

    /** 移除单项；移除当前播放项时自动播放下一项。 */
    public void remove(long episodeId) {
        controller.removeFromQueue(episodeId);
    }

    /** 拖动排序。 */
    public void move(int fromIndex, int toIndex) {
        controller.moveInQueue(fromIndex, toIndex);
    }

    /** 清空队列并停止播放。 */
    public void clear() {
        controller.clearQueue();
    }

    /** 播放队列中的指定项（不改变队列顺序）。 */
    public void playItem(long episodeId) {
        controller.playQueueItem(episodeId);
    }

    private void publish() {
        state.setValue(new QueueUiState(entries, currentEpisodeId));
    }
}
