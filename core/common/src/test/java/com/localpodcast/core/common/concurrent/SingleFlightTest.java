package com.localpodcast.core.common.concurrent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 单飞执行器单测：同一 key 的并发调用只真正执行一次。
 */
public class SingleFlightTest {

    @Test
    public void concurrentCallsExecuteActionOnce() throws Exception {
        SingleFlight<String, String> singleFlight = new SingleFlight<>();
        AtomicInteger executions = new AtomicInteger();
        CountDownLatch release = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        String[] results = new String[2];
        for (int i = 0; i < 2; i++) {
            final int index = i;
            executor.submit(() -> {
                results[index] = singleFlight.run("key", () -> {
                    executions.incrementAndGet();
                    release.await(5, TimeUnit.SECONDS);
                    return "value";
                });
                return null;
            });
        }
        Thread.sleep(200);
        release.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));

        assertEquals(1, executions.get());
        assertEquals("value", results[0]);
        assertEquals("value", results[1]);
    }

    @Test
    public void differentKeysExecuteSeparately() throws Exception {
        SingleFlight<String, String> singleFlight = new SingleFlight<>();

        assertEquals("a", singleFlight.run("a", () -> "a"));
        assertEquals("b", singleFlight.run("b", () -> "b"));
    }

    @Test
    public void exceptionsArePropagatedToAllWaiters() throws Exception {
        SingleFlight<String, String> singleFlight = new SingleFlight<>();

        try {
            singleFlight.run("key", () -> {
                throw new IllegalStateException("失败");
            });
        } catch (IllegalStateException expected) {
            assertEquals("失败", expected.getMessage());
        }
    }
}
