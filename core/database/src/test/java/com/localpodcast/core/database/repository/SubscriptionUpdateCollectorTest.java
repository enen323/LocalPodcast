package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.database.entity.InboxFeedEpisode;
import com.localpodcast.core.model.SubscriptionUpdateSummary;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 订阅更新通知聚合单测：按播客开关过滤、去重订阅与计数。
 */
public class SubscriptionUpdateCollectorTest {

    @Test
    public void buildAggregatesOnlyNotifiedFeeds() {
        Map<Long, String> titles = new HashMap<>();
        titles.put(1L, "播客A");
        titles.put(2L, "播客B");

        SubscriptionUpdateSummary summary = SubscriptionUpdateCollector.build(Arrays.asList(
                entry(1L, 10L), entry(1L, 11L), entry(2L, 12L), entry(3L, 13L)), titles);

        assertEquals(2, summary.getFeedCount());
        assertEquals(3, summary.getEpisodeCount());
        assertEquals(2, summary.getFeedTitles().size());
        assertEquals("2 个订阅更新了 3 集", summary.title());
    }

    @Test
    public void buildReturnsEmptyWhenNoFeedOptedIn() {
        assertTrue(SubscriptionUpdateCollector.build(
                Collections.singletonList(entry(1L, 10L)), Collections.emptyMap()).isEmpty());
        assertTrue(SubscriptionUpdateCollector.build(null, Collections.singletonMap(1L, "A")).isEmpty());
    }

    private static InboxFeedEpisode entry(long feedId, long episodeId) {
        InboxFeedEpisode row = new InboxFeedEpisode();
        row.feedId = feedId;
        row.episodeId = episodeId;
        return row;
    }
}
