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
 * <p>M0 骨架：仅验证 {@code @HiltWorker} + {@code @AssistedInject} 注解链路可用，
 * 真正的下载逻辑（Range 续传、并发、暂停/继续、配额淘汰）在 M5 补齐。
 */
@HiltWorker
public class DownloadWorker extends Worker {

    @AssistedInject
    public DownloadWorker(@Assisted @NonNull Context appContext,
                           @Assisted @NonNull WorkerParameters workerParams) {
        super(appContext, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        return Result.success();
    }
}
