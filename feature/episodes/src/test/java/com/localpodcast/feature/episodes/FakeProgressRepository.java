package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * 播放进度仓库替身：记录重置进度的调用。
 */
public final class FakeProgressRepository implements PlaybackProgressRepository {

    private final MutableLiveData<PlaybackProgress> observed = new MutableLiveData<>();

    /** 被重置过的剧集 id。 */
    public final List<Long> resetEpisodeIds = new ArrayList<>();

    @Override
    public LiveData<PlaybackProgress> observeProgress(long episodeId) {
        return observed;
    }

    @Override
    public PlaybackProgress findProgress(long episodeId) {
        return observed.getValue();
    }

    @Override
    public PlaybackProgress findMostRecentlyPlayed() {
        return observed.getValue();
    }

    @Override
    public void save(long episodeId, long positionMs, long durationMs, boolean completed) {
        PlaybackProgress progress = new PlaybackProgress();
        progress.episodeId = episodeId;
        progress.positionMs = positionMs;
        progress.durationMs = durationMs;
        progress.completed = completed;
        observed.setValue(progress);
    }

    @Override
    public void markCompleted(long episodeId, long durationMs) {
        save(episodeId, durationMs, durationMs, true);
    }

    @Override
    public void reset(long episodeId) {
        resetEpisodeIds.add(episodeId);
    }
}
