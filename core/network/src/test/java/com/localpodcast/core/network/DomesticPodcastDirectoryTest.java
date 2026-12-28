package com.localpodcast.core.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.DiscoverItem;
import com.localpodcast.core.model.DiscoverResult;

import org.junit.Test;

import java.util.List;

/**
 * 内置国内 RSS 精选目录单测：分类筛选、热门排序、字段映射与解析失败处理。
 */
public class DomesticPodcastDirectoryTest {

    private static final String CATALOG = """
            {
              "version": 1,
              "podcasts": [
                {
                  "id": "a",
                  "title": "声动早咖啡",
                  "author": "声动活泼",
                  "description": "商业科技晨间播客",
                  "cover": "https://img.example.com/a.jpg",
                  "tags": ["商业科技", "播客"],
                  "popularity": 200,
                  "rssUrl": "https://rss.example.com/a.xml",
                  "platform": "Apple"
                },
                {
                  "id": "b",
                  "title": "无聊斋",
                  "author": "刘旸教主",
                  "description": "笑着遇见人间",
                  "cover": "https://img.example.com/b.jpg",
                  "tags": ["Leisure"],
                  "popularity": 999,
                  "rssUrl": "https://rss.example.com/b.xml",
                  "platform": "Apple"
                },
                {
                  "id": "c",
                  "title": "野史下酒",
                  "author": "主播",
                  "description": "有趣的历史故事",
                  "cover": "https://img.example.com/c.jpg",
                  "tags": ["历史"],
                  "popularity": 100,
                  "rssUrl": "https://rss.example.com/c.xml",
                  "platform": "Lizhi"
                },
                {
                  "title": "缺少 RSS 地址",
                  "popularity": 1
                }
              ]
            }
            """;

    @Test
    public void topReturnsAllSortedByPopularityWithRank() {
        DomesticPodcastDirectory directory = new DomesticPodcastDirectory(CATALOG);

        DiscoverResult result = directory.fetch("TOP", 2);

        assertTrue(result.isSuccess());
        List<DiscoverItem> items = result.getItems();
        assertEquals(2, items.size());
        assertEquals("无聊斋", items.get(0).getTitle());
        assertEquals(1, items.get(0).getRank());
        assertEquals("声动早咖啡", items.get(1).getTitle());
        assertEquals(2, items.get(1).getRank());
        assertEquals("https://rss.example.com/b.xml", items.get(0).getFeedUrl());
        assertEquals("https://img.example.com/b.jpg", items.get(0).getImageUrl());
        assertEquals("Leisure", items.get(0).getCategory());
    }

    @Test
    public void categoryKeywordsFilterDomesticCatalog() {
        DomesticPodcastDirectory directory = new DomesticPodcastDirectory(CATALOG);

        DiscoverResult technology = directory.fetch("TECHNOLOGY", 10);
        assertTrue(technology.isSuccess());
        assertEquals(1, technology.getItems().size());
        assertEquals("声动早咖啡", technology.getItems().get(0).getTitle());
        assertEquals(0, technology.getItems().get(0).getRank());

        DiscoverResult history = directory.fetch("HISTORY", 10);
        assertEquals(1, history.getItems().size());
        assertEquals("野史下酒", history.getItems().get(0).getTitle());
    }

    @Test
    public void narrowCategoryFallsBackToPopularList() {
        DomesticPodcastDirectory directory = new DomesticPodcastDirectory(CATALOG);

        DiscoverResult sports = directory.fetch("SPORTS", 10);

        assertTrue(sports.isSuccess());
        assertFalse(sports.getItems().isEmpty());
        assertEquals("无聊斋", sports.getItems().get(0).getTitle());
    }

    @Test
    public void malformedCatalogReturnsFailure() {
        DomesticPodcastDirectory directory = new DomesticPodcastDirectory("not-json");

        DiscoverResult result = directory.fetch("TOP", 10);

        assertFalse(result.isSuccess());
        assertTrue(result.getItems().isEmpty());
    }
}
