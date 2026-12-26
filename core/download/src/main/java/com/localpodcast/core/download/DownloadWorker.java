package com.localpodcast.core.download;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.hilt.work.HiltWorker;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import dagger.assisted.Assisted;
import dagger.assisted.AssistedInject;

/**
 * 下载任务 Worker。
 *
 * <p>任务本身只做一件事：把剧集 id 交给 {@link DownloadTaskRunner} 执行完整的下载状态流转，
 * 再把执行结果映射为 WorkManager 的结果——可重试故障返回 {@code retry()} 以触发指数退避，
 * 其余情况返回 {@code success()}。
 *
 * <p>执行前先判断网络是否满足要求：不满足时任务保持排队状态并记录原因，
 * 返回 {@code retry()} 等待网络恢复后重试，而不是让任务无声无息地停在排队中。
 */
@HiltWorker
public class DownloadWorker extends Worker {

    /** 输入数据中的剧集 id 键。 */
    public static final String KEY_EPISODE_ID = "episode_id";

    /** 输入数据中的"是否要求不计费网络"键。 */
    public static final String KEY_REQUIRE_UNMETERED = "require_unmetered";

    /** 网络不可用时的提示文案。 */
    public static final String MESSAGE_WAITING_FOR_NETWORK = "等待网络连接";

    /** 网络可用但当前为计费网络时的提示文案。 */
    public static final String MESSAGE_WAITING_FOR_UNMETERED = "等待不计费网络（Wi-Fi）";

    private final DownloadTaskRunner runner;
    private final NetworkAvailability networkAvailability;

    @AssistedInject
    public DownloadWorker(@Assisted @NonNull Context appContext,
                          @Assisted @NonNull WorkerParameters workerParams,
                          DownloadTaskRunner runner,
                          NetworkAvailability networkAvailability) {
        super(appContext, workerParams);
        this.runner = runner;
        this.networkAvailability = networkAvailability;
    }

    @NonNull
    @Override
    public Result doWork() {
        long episodeId = getInputData().getLong(KEY_EPISODE_ID, 0L);
        if (episodeId <= 0L) {
            return Result.success();
        }
        if (isStopped()) {
            return Result.success();
        }
        String blocked = networkBlockReason();
        if (blocked != null) {
            runner.markWaitingForNetwork(episodeId, blocked);
            return Result.retry();
        }
        DownloadTaskRunner.Result result = runner.run(episodeId);
        if (result.getStatus() == DownloadTaskRunner.Status.RETRY) {
            return Result.retry();
        }
        return Result.success();
    }

    /**
     * 网络不满足要求时的原因；可以开始下载时返回 null。
     */
    private String networkBlockReason() {
        if (networkAvailability == null) {
            return null;
        }
        if (!networkAvailability.isConnected()) {
            return MESSAGE_WAITING_FOR_NETWORK;
        }
        if (getInputData().getBoolean(KEY_REQUIRE_UNMETERED, false)
                && !networkAvailability.isUnmetered()) {
            return MESSAGE_WAITING_FOR_UNMETERED;
        }
        return null;
    }
}
