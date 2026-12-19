package com.localpodcast.feature.subscriptions;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.time.Clock;
import dagger.hilt.android.lifecycle.HiltViewModel;

import javax.inject.Inject;

/**
 * 订阅页 ViewModel 占位实现。
 */
@HiltViewModel
public class SubscriptionsViewModel extends ViewModel {

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<Long> refreshedAt = new MutableLiveData<>();

    private final Clock clock;

    @Inject
    public SubscriptionsViewModel(Clock clock) {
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
