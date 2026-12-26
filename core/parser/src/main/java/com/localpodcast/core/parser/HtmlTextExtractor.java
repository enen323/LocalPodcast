package com.localpodcast.core.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

/**
 * HTML 纯文本提取工具。
 *
 * <p>M0 骨架：只验证 Jsoup 依赖可用；命名空间解析管线、shownotes 白名单清洗
 * 与字幕/章节解析在 M1 补齐。
 */
public final class HtmlTextExtractor {

    private HtmlTextExtractor() {
    }

    public static String extractPlainText(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        Document document = Jsoup.parse(html);
        return document.text();
    }
}
