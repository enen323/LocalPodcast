package com.localpodcast.core.parser.chapters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.Chapter;

import org.junit.Test;

import java.util.List;

/**
 * Podcasting 2.0 章节 JSON 解析单测。
 */
public class ChaptersParserTest {

    @Test
    public void validChaptersAreParsed() {
        String json = "{\"chapters\":["
                + "{\"startTime\":0,\"title\":\"开场\"},"
                + "{\"startTime\":60,\"title\":\"正题\",\"img\":\"https://example.com/a.png\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(2, chapters.size());
        assertEquals("开场", chapters.get(0).getTitle());
        assertEquals(0L, chapters.get(0).getStartMs());
        assertEquals("正题", chapters.get(1).getTitle());
        assertEquals(60_000L, chapters.get(1).getStartMs());
        assertEquals("https://example.com/a.png", chapters.get(1).getImageUrl());
    }

    @Test
    public void explicitEndTimeIsKept() {
        String json = "{\"chapters\":[{\"startTime\":0,\"endTime\":30,"
                + "\"title\":\"开场\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(30_000L, chapters.get(0).getEndMs());
    }

    @Test
    public void missingEndTimeEndsAtTheNextChapter() {
        String json = "{\"chapters\":["
                + "{\"startTime\":0,\"title\":\"开场\"},"
                + "{\"startTime\":60,\"title\":\"正题\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(60_000L, chapters.get(0).getEndMs());
        assertEquals(Chapter.UNKNOWN_END, chapters.get(1).getEndMs());
    }

    @Test
    public void millisecondFieldsArePreferred() {
        String json = "{\"chapters\":[{\"startTimeMillis\":1500,\"title\":\"开场\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(1_500L, chapters.get(0).getStartMs());
    }

    @Test
    public void veryLargeNumericValuesAreReadAsMilliseconds() {
        String json = "{\"chapters\":[{\"startTime\":90000,\"title\":\"开场\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(90_000L, chapters.get(0).getStartMs());
    }

    @Test
    public void stringTimestampsAreSupported() {
        String json = "{\"chapters\":[{\"startTime\":\"00:01:30\",\"title\":\"开场\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(90_000L, chapters.get(0).getStartMs());
    }

    @Test
    public void tocArrayIsSupported() {
        String json = "{\"toc\":[{\"startTime\":10,\"title\":\"开场\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(1, chapters.size());
        assertEquals(10_000L, chapters.get(0).getStartMs());
    }

    @Test
    public void invalidJsonProducesNoChapters() {
        assertTrue(ChaptersParser.parse("not json").isEmpty());
        assertTrue(ChaptersParser.parse("").isEmpty());
        assertTrue(ChaptersParser.parse(null).isEmpty());
        assertTrue(ChaptersParser.parse("[1,2,3]").isEmpty());
    }

    @Test
    public void missingChapterArrayProducesNoChapters() {
        assertTrue(ChaptersParser.parse("{\"title\":\"无章节\"}").isEmpty());
    }

    @Test
    public void chapterWithoutStartTimeIsSkipped() {
        String json = "{\"chapters\":[{\"title\":\"没有起点\"},"
                + "{\"startTime\":5,\"title\":\"正常\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(1, chapters.size());
        assertEquals("正常", chapters.get(0).getTitle());
    }

    @Test
    public void endTimeBeforeStartTimeIsIgnored() {
        String json = "{\"chapters\":[{\"startTime\":60,\"endTime\":10,"
                + "\"title\":\"开场\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals(Chapter.UNKNOWN_END, chapters.get(0).getEndMs());
    }

    @Test
    public void chaptersAreSortedByStartTime() {
        String json = "{\"chapters\":["
                + "{\"startTime\":120,\"title\":\"第三\"},"
                + "{\"startTime\":0,\"title\":\"第一\"},"
                + "{\"startTime\":60,\"title\":\"第二\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals("第一", chapters.get(0).getTitle());
        assertEquals("第二", chapters.get(1).getTitle());
        assertEquals("第三", chapters.get(2).getTitle());
    }

    @Test
    public void linkFieldIsRead() {
        String json = "{\"chapters\":[{\"startTime\":0,\"title\":\"开场\","
                + "\"url\":\"https://example.com/chapter\"}]}";

        List<Chapter> chapters = ChaptersParser.parse(json);

        assertEquals("https://example.com/chapter", chapters.get(0).getLink());
    }
}
