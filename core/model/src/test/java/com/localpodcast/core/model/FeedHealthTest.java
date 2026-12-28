package com.localpodcast.core.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.common.error.ErrorType;

import org.junit.Test;

/**
 * 订阅源健康检查分类与状态机单测。
 */
public class FeedHealthTest {

    @Test
    public void categorizesErrorsByTypeAndStatusCode() {
        assertEquals(FeedHealth.ErrorCategory.INVALID,
                FeedHealth.categorize(ErrorType.NOT_FOUND, 404));
        assertEquals(FeedHealth.ErrorCategory.INVALID,
                FeedHealth.categorize(ErrorType.HTTP, 410));
        assertEquals(FeedHealth.ErrorCategory.TIMEOUT,
                FeedHealth.categorize(ErrorType.TIMEOUT, 0));
        assertEquals(FeedHealth.ErrorCategory.TIMEOUT,
                FeedHealth.categorize(ErrorType.NETWORK, 0));
        assertEquals(FeedHealth.ErrorCategory.MALFORMED,
                FeedHealth.categorize(ErrorType.PARSE, 200));
        assertEquals(FeedHealth.ErrorCategory.SERVER_ERROR,
                FeedHealth.categorize(ErrorType.HTTP, 503));
        assertEquals(FeedHealth.ErrorCategory.UNKNOWN,
                FeedHealth.categorize(ErrorType.HTTP, 403));
    }

    @Test
    public void statusReflectsConsecutiveFailures() {
        assertEquals(FeedHealth.Status.HEALTHY, FeedHealth.statusOf(0));
        assertEquals(FeedHealth.Status.DEGRADED, FeedHealth.statusOf(1));
        assertEquals(FeedHealth.Status.DEGRADED, FeedHealth.statusOf(2));
        assertEquals(FeedHealth.Status.BROKEN, FeedHealth.statusOf(3));
        assertEquals(FeedHealth.Status.BROKEN, FeedHealth.statusOf(10));
    }

    @Test
    public void summaryOnlyCountsOptedInFeeds() {
        SubscriptionUpdateSummary summary = new SubscriptionUpdateSummary(2, 5,
                java.util.Arrays.asList("播客A", "播客B"));
        assertFalse(summary.isEmpty());
        assertEquals("2 个订阅更新了 5 集", summary.title());
        assertEquals("播客A、播客B", summary.details());
        assertTrue(new SubscriptionUpdateSummary(0, 0, null).isEmpty());
    }
}
