package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.parser.date.DateParser;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * Dublin Core 命名空间处理器（作者与日期的备选来源）。
 */
public final class DublinCoreNamespaceHandler implements NamespaceHandler {

    private static final String PREFIX = "dc";

    @Override
    public boolean supports(String prefix, String localName, boolean inItem) {
        return PREFIX.equals(prefix);
    }

    @Override
    public void onStart(ParseContext context, String prefix, String localName, XmlPullParser parser) {
        // 仅有文本内容
    }

    @Override
    public void onEnd(ParseContext context, String prefix, String localName, String text,
                      Map<String, String> attributes) {
        switch (localName) {
            case "creator":
                if (SyndicationCoreHandler.isBlank(context.feed.author)) {
                    context.feed.author = text;
                }
                break;
            case "date":
                if (context.inItem && context.episode != null
                        && context.episode.publishedAt == null) {
                    context.episode.publishedAt = DateParser.parseDate(text);
                }
                break;
            default:
                break;
        }
    }
}
