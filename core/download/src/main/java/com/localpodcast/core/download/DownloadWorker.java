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
 */
@HiltWorker
public class DownloadWorker extends Worker {

    /** 输入数据中的剧集 id 键。 */
    public static final String KEY_EPISODE_ID = "episode_id";

    private final DownloadTaskRunner runner;

    @AssistedInject
    public DownloadWorker(@Assisted @NonNull Context appContext,
                          @Assisted @NonNull WorkerParameters workerParams,
                          DownloadTaskRunner runner) {
        super(appContext, workerParams);
        this.runner = runner;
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
        DownloadTaskRunner.Result result = runner.run(episodeId);
        if (result.getStatus() == DownloadTaskRunner.Status.RETRY) {
            return Result.retry();
        }
        return Result.success();
    }
}
