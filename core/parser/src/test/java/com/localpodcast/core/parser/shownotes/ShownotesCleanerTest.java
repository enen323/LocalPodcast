package com.localpodcast.core.parser.shownotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/**
 * shownotes 清洗与时间戳识别单测。
 */
public class ShownotesCleanerTest {

    @Test
    public void nullInputProducesEmptyContent() {
        ShownotesContent content = ShownotesCleaner.clean(null);

        assertNotNull(content);
        assertTrue(content.isEmpty());
        assertEquals(0, content.getImageUrls().size());
        assertEquals(0, content.getTimestampLinks().size());
    }

    @Test
    public void scriptAndStyleElementsAreRemoved() {
        ShownotesContent content = ShownotesCleaner.clean(
                "<p>正文</p><script>alert(1)</script><style>.a{color:red}</style>");

        String html = content.getHtml();
        assertFalse(html.contains("script"));
        assertFalse(html.contains("style"));
        assertFalse(html.contains("alert"));
        assertTrue(html.contains("正文"));
    }

    @Test
    public void iframeIsRemoved() {
        ShownotesContent content = ShownotesCleaner.clean("<p>正文</p><iframe src=\"http://x\"></iframe>");

        assertFalse(content.getHtml().contains("iframe"));
        assertTrue(content.getHtml().contains("正文"));
    }

    @Test
    public void eventAttributesAreRemoved() {
        ShownotesContent content = ShownotesCleaner.clean(
                "<p onclick=\"steal()\" onmouseover=\"x()\">正文</p>");

        String html = content.getHtml();
        assertFalse(html.contains("onclick"));
        assertFalse(html.contains("onmouseover"));
        assertTrue(html.contains("正文"));
    }

    @Test
    public void javascriptLinksAreFiltered() {
        ShownotesContent content = ShownotesCleaner.clean(
                "<a href=\"javascript:alert(1)\">点我</a><a href=\"https://example.com\">正常</a>");

        String html = content.getHtml();
        assertFalse(html.contains("javascript:"));
        assertTrue(html.contains("https://example.com"));
    }

    @Test
    public void paragraphsListsLinksAndImagesAreKept() {
        ShownotesContent content = ShownotesCleaner.clean(
                "<p>段落</p><ul><li>条目</li></ul><a href=\"https://example.com\">链接</a>"
                        + "<img src=\"https://example.com/a.png\" alt=\"图\">");

        String html = content.getHtml();
        assertTrue(html.contains("<p>"));
        assertTrue(html.contains("<ul>"));
        assertTrue(html.contains("<li>"));
        assertTrue(html.contains("https://example.com"));
        assertTrue(html.contains("<img"));
        assertEquals(1, content.getImageUrls().size());
        assertEquals("https://example.com/a.png", content.getImageUrls().get(0));
    }

    @Test
    public void timestampTextIsParsedToMilliseconds() {
        assertEquals(Long.valueOf(750_000L), ShownotesCleaner.parseTimestamp("00:12:30"));
        assertEquals(Long.valueOf(750_000L), ShownotesCleaner.parseTimestamp("12:30"));
        assertEquals(Long.valueOf(3_723_000L), ShownotesCleaner.parseTimestamp("1:02:03"));
        assertNull(ShownotesCleaner.parseTimestamp("没有时间"));
        assertNull(ShownotesCleaner.parseTimestamp("99:99"));
    }

    @Test
    public void timestampLinksAreAnnotated() {
        ShownotesContent content = ShownotesCleaner.clean(
                "<a href=\"https://example.com/ep\">00:12:30</a>");

        List<TimestampLink> links = content.getTimestampLinks();
        assertEquals(1, links.size());
        assertEquals(750_000L, links.get(0).getPositionMs());
        assertTrue(content.getHtml().contains(ShownotesCleaner.timestampUri(750_000L)));
    }

    @Test
    public void timestampFragmentInHrefIsRecognized() {
        ShownotesContent content = ShownotesCleaner.clean(
                "<a href=\"https://example.com/ep#t=12:30\">章节</a>");

        assertEquals(1, content.getTimestampLinks().size());
        assertEquals(750_000L, content.getTimestampLinks().get(0).getPositionMs());
    }

    @Test
    public void timestampUriIsParsedBackToPosition() {
        assertEquals(Long.valueOf(1_500L),
                ShownotesCleaner.parseTimestampUri(ShownotesCleaner.timestampUri(1_500L)));
        assertNull(ShownotesCleaner.parseTimestampUri("https://example.com"));
    }

    @Test
    public void largeHtmlIsCleanedWithoutFailure() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < 2_000; i++) {
            builder.append("<p>段落").append(i).append(" <a href=\"https://example.com/")
                    .append(i).append("\">00:12:30</a></p>");
        }
        String html = builder.toString();

        long start = System.currentTimeMillis();
        ShownotesContent content = ShownotesCleaner.clean(html);
        long elapsed = System.currentTimeMillis() - start;

        assertTrue(html.length() > 100_000);
        assertTrue(content.getHtml().length() > 0);
        assertEquals(2_000, content.getTimestampLinks().size());
        assertTrue("清洗耗时过长：" + elapsed + "ms", elapsed < 5_000L);
    }
}
