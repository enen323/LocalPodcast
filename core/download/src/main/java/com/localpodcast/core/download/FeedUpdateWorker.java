package com.localpodcast.core.download;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorker;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.localpodcast.core.model.RefreshInterval;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.SettingsRepository;
import com.localpodcast.core.model.repository.SubscriptionUpdateNotifier;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

/**
 * 后台定时刷新 Worker。
 *
 * <p>按设置中的间隔刷新全部 {@code keepUpdated=true} 的订阅，复用订阅仓库的条件请求与失败处理：
 * 304 不改动数据，失败只记录错误并保留旧数据，刷新完成后 Room LiveData 自动刷新界面。
 */
@HiltWorker
public class FeedUpdateWorker extends Worker {

    private final FeedRepository feedRepository;
    private final SettingsRepository settingsRepository;
    private final SubscriptionUpdateNotifier subscriptionUpdateNotifier;

    @AssistedInject
    public FeedUpdateWorker(@Assisted @NonNull Context appContext,
                            @Assisted @NonNull WorkerParameters workerParams,
                            FeedRepository feedRepository,
                            SettingsRepository settingsRepository,
                            SubscriptionUpdateNotifier subscriptionUpdateNotifier) {
        super(appContext, workerParams);
        this.feedRepository = feedRepository;
        this.settingsRepository = settingsRepository;
        this.subscriptionUpdateNotifier = subscriptionUpdateNotifier;
    }

    @NonNull
    @Override
    public Result doWork() {
        RefreshInterval interval = settingsRepository.getRefreshInterval();
        if (interval == null || !interval.isEnabled()) {
            // 已关闭定时刷新：直接结束，不做任何网络请求
            return Result.success();
        }
        try {
            feedRepository.refreshAll();
            if (subscriptionUpdateNotifier != null) {
                subscriptionUpdateNotifier.notifySubscriptionUpdates();
            }
        } catch (RuntimeException e) {
            // 单个订阅失败不应中断其它订阅，错误由订阅仓库记录到 lastError
            return Result.success();
        }
        return Result.success();
    }
}
