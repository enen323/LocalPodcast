package com.localpodcast.core.common.time;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClockTest {

    @Test
    public void systemClockReturnsCurrentMillis() {
        long before = System.currentTimeMillis();
        long now = new SystemClock().nowMillis();
        long after = System.currentTimeMillis();

        assertTrue("now should not be before the captured instant", now >= before);
        assertTrue("now should not be after the captured instant", now <= after);
    }

    @Test
    public void clockIsInjectable() {
        Clock fixed = () -> 42L;

        assertEquals(42L, fixed.nowMillis());
    }
}
