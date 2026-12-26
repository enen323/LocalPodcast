package com.localpodcast.core.database;

import androidx.lifecycle.LiveData;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 测试辅助：等待 LiveData 首次产出值。
 */
public final class LiveDataTestSupport {

    private LiveDataTestSupport() {
    }

    /**
     * 订阅并等待首个值。
     */
    public static <T> T awaitValue(LiveData<T> liveData) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> holder = new AtomicReference<>();
        liveData.observeForever(value -> {
            holder.set(value);
            latch.countDown();
        });
        latch.await(5, TimeUnit.SECONDS);
        liveData.removeObservers(null);
        return holder.get();
    }
}
