package com.localpodcast.core.download;

import android.os.StatFs;

import java.io.File;

/**
 * 基于 {@link StatFs} 的可用空间查询。
 */
public final class StatFsStorageSpaceChecker implements StorageSpaceChecker {

    private final File directory;

    public StatFsStorageSpaceChecker(File directory) {
        this.directory = directory;
    }

    @Override
    public long availableBytes() {
        try {
            String path = directory == null ? "/" : directory.getAbsolutePath();
            return new StatFs(path).getAvailableBytes();
        } catch (RuntimeException e) {
            // 无法读取时按"空间充足"处理，由下载过程本身兜底
            return Long.MAX_VALUE;
        }
    }
}
