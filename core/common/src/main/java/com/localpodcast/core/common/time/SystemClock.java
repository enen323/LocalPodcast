package com.localpodcast.core.common.time;

/**
 * 基于系统时钟的实现。
 */
public final class SystemClock implements Clock {

    @Override
    public long nowMillis() {
        return System.currentTimeMillis();
    }
}
