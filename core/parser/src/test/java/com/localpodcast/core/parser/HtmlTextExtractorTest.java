package com.localpodcast.core.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 验证 Jsoup 依赖可用，shownotes 清洗的基础提取行为符合预期。
 */
public class HtmlTextExtractorTest {

    @Test
    public void plainTextIsExtractedFromHtml() {
        String text = HtmlTextExtractor.extractPlainText("<p>Hello <b>podcast</b></p>");

        assertTrue(text.contains("Hello"));
        assertTrue(text.contains("podcast"));
    }

    @Test
    public void nullAndEmptyInputProduceEmptyText() {
        assertEquals("", HtmlTextExtractor.extractPlainText(null));
        assertEquals("", HtmlTextExtractor.extractPlainText(""));
    }

    @Test
    public void scriptContentIsNotPartOfExtractedText() {
        String text = HtmlTextExtractor.extractPlainText(
                "<div>visible<script>alert('x')</script></div>");

        assertTrue(text.contains("visible"));
        assertFalse(text.contains("alert"));
    }
}
