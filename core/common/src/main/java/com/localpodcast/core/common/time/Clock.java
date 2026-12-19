package com.localpodcast.core.common.time;

/**
 * 时钟抽象，便于在测试中注入固定时间。
 */
public interface Clock {

    long nowMillis();
}
