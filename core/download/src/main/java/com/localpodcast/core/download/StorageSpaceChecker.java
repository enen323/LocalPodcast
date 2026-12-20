package com.localpodcast.core.download;

/**
 * 设备可用空间查询接口，便于在测试中注入固定容量。
 */
public interface StorageSpaceChecker {

    /** 可用空间（字节）。 */
    long availableBytes();
}
