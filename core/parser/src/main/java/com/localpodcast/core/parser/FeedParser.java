package com.localpodcast.core.parser;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.ParseResult;
import com.localpodcast.core.parser.syndication.ContentNamespaceHandler;
import com.localpodcast.core.parser.syndication.DublinCoreNamespaceHandler;
import com.localpodcast.core.parser.syndication.GuidFactory;
import com.localpodcast.core.parser.syndication.ItunesNamespaceHandler;
import com.localpodcast.core.parser.syndication.MediaNamespaceHandler;
import com.localpodcast.core.parser.syndication.NamespaceHandler;
import com.localpodcast.core.parser.syndication.ParseContext;
import com.localpodcast.core.parser.syndication.PodcastingNamespaceHandler;
import com.localpodcast.core.parser.syndication.SyndicationCoreHandler;
import com.localpodcast.core.parser.xml.XmlEncoding;
import com.localpodcast.core.parser.xml.XmlParsers;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 订阅源解析器：RSS 2.0 与 Atom 1.0 的命名空间处理器管线。
 *
 * <p>管线按“前缀 + 元素名”把元素分发给各命名空间处理器（核心 RSS/Atom、iTunes、Content、Media、
 * Podcasting 2.0、Dublin Core），未知前缀或未知元素直接忽略。
 *
 * <p>容错约定：
 * <ul>
 *   <li>单条剧集缺少标题时跳过该条并记录原因，其余剧集照常解析；</li>
 *   <li>缺少媒体地址的剧集照常入库，仅标记为不可播放；</li>
 *   <li>整体 XML 损坏时返回错误结果，不抛异常，调用方据此保持本地数据不变；</li>
 *   <li>编码按 XML 声明解码，支持 UTF-8 与 ISO-8859-1。</li>
 * </ul>
 */
public class FeedParser {

    private final List<NamespaceHandler> handlers;

    public FeedParser() {
        this(Arrays.asList(
                new SyndicationCoreHandler(),
                new ItunesNamespaceHandler(),
                new ContentNamespaceHandler(),
                new MediaNamespaceHandler(),
                new PodcastingNamespaceHandler(),
                new DublinCoreNamespaceHandler()));
    }

    public FeedParser(List<NamespaceHandler> handlers) {
        this.handlers = new ArrayList<>(handlers);
    }

    /**
     * 解析订阅源字节内容。
     *
     * @param raw     原始字节（按 XML 声明解码）
     * @param feedUrl 订阅地址，用于兜底标题与合成标识
     */
    public ParseResult parse(byte[] raw, String feedUrl) {
        return parseText(XmlEncoding.decode(raw), feedUrl);
    }

    /**
     * 解析订阅源文本内容。
     */
    public ParseResult parse(String xml, String feedUrl) {
        return parseText(xml == null ? "" : xml, feedUrl);
    }

    private ParseResult parseText(String text, String feedUrl) {
        if (text.trim().isEmpty()) {
            return ParseResult.error("订阅内容为空");
        }
        ParseContext context = new ParseContext();
        context.feed.url = feedUrl;
        List<Episode> episodes = new ArrayList<>();
        XmlPullParser parser = XmlParsers.newParser();
        try {
            parser.setInput(new StringReader(text));
            walk(parser, context, episodes);
        } catch (XmlPullParserException e) {
            return ParseResult.error("订阅内容不是合法 XML：" + e.getMessage());
        } catch (IOException e) {
            return ParseResult.error("读取订阅内容失败：" + e.getMessage());
        } catch (RuntimeException e) {
            return ParseResult.error("订阅内容解析异常：" + e.getMessage());
        }
        return buildResult(context, episodes);
    }

    private void walk(XmlPullParser parser, ParseContext context, List<Episode> episodes) throws XmlPullParserException, IOException {
        Deque<ElementState> stack = new ArrayDeque<>();
        boolean inItem = false;
        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            switch (event) {
                case XmlPullParser.START_TAG: {
                    String qualified = parser.getName();
                    String prefix = prefixOf(qualified);
                    String local = localOf(qualified);
                    Map<String, String> attributes = readAttributes(parser);
                    stack.push(new ElementState(prefix, local, attributes));
                    if (stack.size() == 1) {
                        if ("feed".equals(local)) {
                            context.atomDocument = true;
                        }
                    } else if (!inItem && isItemElement(local)) {
                        startItem(context);
                        inItem = true;
                        context.inItem = true;
                    } else {
                        dispatchStart(context, prefix, local, parser);
                    }
                    break;
                }
                case XmlPullParser.TEXT:
                case XmlPullParser.CDSECT:
                case XmlPullParser.ENTITY_REF:
                case XmlPullParser.IGNORABLE_WHITESPACE: {
                    if (!stack.isEmpty()) {
                        stack.peek().append(parser.getText());
                    }
                    break;
                }
                case XmlPullParser.END_TAG: {
                    ElementState state = stack.pop();
                    if (!stack.isEmpty()) {
                        stack.peek().append(state.text());
                    }
                    if (inItem && isItemElement(state.local)) {
                        finishItem(context, episodes);
                        inItem = false;
                        context.inItem = false;
                    } else {
                        dispatchEnd(context, state);
                    }
                    break;
                }
                default:
                    break;
            }
            event = parser.next();
        }
        if (!stack.isEmpty()) {
            throw new XmlPullParserException("XML 结构不完整：仍有未闭合的元素");
        }
    }

    private void dispatchStart(ParseContext context, String prefix, String local, XmlPullParser parser)
            throws XmlPullParserException, IOException {
        for (NamespaceHandler handler : handlers) {
            if (handler.supports(prefix, local, context.inItem)) {
                handler.onStart(context, prefix, local, parser);
                return;
            }
        }
        // 未知标签：忽略
    }

    private void dispatchEnd(ParseContext context, ElementState state) throws XmlPullParserException, IOException {
        for (NamespaceHandler handler : handlers) {
            if (handler.supports(state.prefix, state.local, context.inItem)) {
                handler.onEnd(context, state.prefix, state.local, state.text(), state.attributes);
                return;
            }
        }
        // 未知标签：忽略
    }

    private void startItem(ParseContext context) {
        context.itemIndex++;
        context.episode = new Episode();
        context.itemCategories.clear();
    }

    private void finishItem(ParseContext context, List<Episode> episodes) {
        Episode episode = context.episode;
        context.episode = null;
        if (episode == null) {
            return;
        }
        if (episode.title == null || episode.title.trim().isEmpty()) {
            context.skip(identifierOf(episode), "缺少标题");
            context.itemCategories.clear();
            return;
        }
        if (episode.guid == null || episode.guid.trim().isEmpty()) {
            episode.guid = GuidFactory.synthesize(episode.enclosureUrl, episode.link, episode.title,
                    episode.publishedAt);
        }
        if (episode.mimeType != null
                && episode.mimeType.toLowerCase(Locale.ROOT).startsWith("video/")) {
            episode.mediaKind = MediaKind.VIDEO;
        } else {
            episode.mediaKind = MediaKind.AUDIO;
        }
        context.categories.addAll(context.itemCategories);
        context.itemCategories.clear();
        episodes.add(episode);
    }

    private ParseResult buildResult(ParseContext context, List<Episode> episodes) {
        Feed feed = context.feed;
        if (feed.title == null || feed.title.trim().isEmpty()) {
            feed.title = feed.url;
        }
        feed.imageUrl = context.rssImageUrl != null ? context.rssImageUrl : context.itunesImageUrl;
        feed.categories.clear();
        feed.categories.addAll(context.categories);
        return ParseResult.success(feed, episodes, context.skippedItems);
    }

    private static String identifierOf(Episode episode) {
        if (episode.guid != null && !episode.guid.trim().isEmpty()) {
            return episode.guid.trim();
        }
        if (episode.link != null && !episode.link.trim().isEmpty()) {
            return episode.link.trim();
        }
        return "第 " + (episode.title == null ? "?" : episode.title) + " 项";
    }

    private static boolean isItemElement(String localName) {
        return "item".equals(localName) || "entry".equals(localName);
    }

    private static String prefixOf(String qualifiedName) {
        int index = qualifiedName.indexOf(':');
        return index < 0 ? "" : qualifiedName.substring(0, index);
    }

    private static String localOf(String qualifiedName) {
        int index = qualifiedName.indexOf(':');
        return index < 0 ? qualifiedName : qualifiedName.substring(index + 1);
    }

    private static Map<String, String> readAttributes(XmlPullParser parser) {
        Map<String, String> attributes = new LinkedHashMap<>();
        int count = parser.getAttributeCount();
        for (int i = 0; i < count; i++) {
            attributes.put(parser.getAttributeName(i), parser.getAttributeValue(i));
        }
        return attributes;
    }

    /** 元素状态：记录前缀、元素名、属性与累积文本。 */
    private static final class ElementState {

        private final String prefix;
        private final String local;
        private final Map<String, String> attributes;
        private final StringBuilder buffer = new StringBuilder();

        ElementState(String prefix, String local, Map<String, String> attributes) {
            this.prefix = prefix;
            this.local = local;
            this.attributes = attributes;
        }

        void append(String text) {
            if (text != null) {
                buffer.append(text);
            }
        }

        String text() {
            return buffer.toString().trim();
        }
    }
}
