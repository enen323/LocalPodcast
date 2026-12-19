package com.localpodcast.feature.player;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.time.Clock;
import dagger.hilt.android.lifecycle.HiltViewModel;

import javax.inject.Inject;

/**
 * 播放器页 ViewModel 占位实现。
 */
@HiltViewModel
public class PlayerViewModel extends ViewModel {

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Long> refreshedAt = new MutableLiveData<>();

    private final Clock clock;

    @Inject
    public PlayerViewModel(Clock clock) {
        this.clock = clock;
        refreshedAt.setValue(clock.nowMillis());
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<Long> getRefreshedAt() {
        return refreshedAt;
    }
}
