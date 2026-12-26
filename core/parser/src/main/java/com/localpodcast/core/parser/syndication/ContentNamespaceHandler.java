package com.localpodcast.core.parser.syndication;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * Content 模块命名空间处理器（{@code content:encoded}）。
 */
public final class ContentNamespaceHandler implements NamespaceHandler {

    private static final String PREFIX = "content";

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
        if (!"encoded".equals(localName) || !context.inItem || context.episode == null) {
            return;
        }
        if (SyndicationCoreHandler.isBlank(context.episode.contentHtml)) {
            context.episode.contentHtml = text;
        }
    }
}
