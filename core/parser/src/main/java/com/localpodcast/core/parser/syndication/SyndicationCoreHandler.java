package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.parser.date.DateParser;
import com.localpodcast.core.model.Episode;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * RSS 2.0 与 Atom 1.0 核心元素处理器（无前缀元素）。
 *
 * <p>同一个处理器覆盖两种格式：RSS 的元素文本承载内容，Atom 的 {@code link} 用属性承载地址，
 * {@code category} 用 {@code term} 属性承载分类名。
 */
public final class SyndicationCoreHandler implements NamespaceHandler {

    private static final String LINK = "link";
    private static final String CATEGORY = "category";

    @Override
    public boolean supports(String prefix, String localName, boolean inItem) {
        return prefix.isEmpty();
    }

    @Override
    public void onStart(ParseContext context, String prefix, String localName, XmlPullParser parser) {
        if ("image".equals(localName)) {
            context.inChannelImage = true;
        }
    }

    @Override
    public void onEnd(ParseContext context, String prefix, String localName, String text,
                      Map<String, String> attributes) {
        if (!context.inItem) {
            handleChannelElement(context, localName, text, attributes);
        } else {
            handleItemElement(context, localName, text, attributes);
        }
    }

    private void handleChannelElement(ParseContext context, String localName, String text,
                                      Map<String, String> attributes) {
        switch (localName) {
            case "title":
                if (!context.inChannelImage) {
                    context.feed.title = text;
                }
                break;
            case "description":
            case "summary":
            case "subtitle":
                if (isBlank(context.feed.description)) {
                    context.feed.description = text;
                }
                break;
            case LINK:
                String href = attributes.get("href");
                if (href != null) {
                    if (isDefaultRelation(attributes.get("rel"))) {
                        context.feed.siteUrl = href;
                    }
                } else if (!context.inChannelImage) {
                    context.feed.siteUrl = text;
                }
                break;
            case "url":
                if (context.inChannelImage) {
                    context.rssImageUrl = text;
                }
                break;
            case "image":
                context.inChannelImage = false;
                break;
            case "logo":
            case "icon":
                if (context.rssImageUrl == null) {
                    context.rssImageUrl = text;
                }
                break;
            case "author":
                break;
            case "name":
                if (context.inChannelImage) {
                    break;
                }
                if (isBlank(context.feed.author)) {
                    context.feed.author = text;
                }
                break;
            case CATEGORY:
                String term = attributes.get("term");
                addCategory(context, context.categories, term != null ? term : text);
                break;
            default:
                break;
        }
    }

    private void handleItemElement(ParseContext context, String localName, String text,
                                   Map<String, String> attributes) {
        Episode episode = context.episode;
        if (episode == null) {
            return;
        }
        switch (localName) {
            case "title":
                episode.title = text;
                break;
            case "description":
            case "summary":
                if (isBlank(episode.description)) {
                    episode.description = text;
                }
                break;
            case "content":
                episode.contentHtml = text;
                break;
            case "guid":
            case "id":
                episode.guid = text;
                break;
            case LINK:
                String href = attributes.get("href");
                if (href != null) {
                    String rel = attributes.get("rel");
                    if ("enclosure".equals(rel)) {
                        applyEnclosure(episode, href, attributes.get("type"), attributes.get("length"));
                    } else if (isDefaultRelation(rel)) {
                        episode.link = href;
                    }
                } else {
                    episode.link = text;
                }
                break;
            case "enclosure":
                applyEnclosure(episode, attributes.get("url"), attributes.get("type"),
                        attributes.get("length"));
                break;
            case "pubDate":
            case "published":
                episode.publishedAt = DateParser.parseDate(text);
                break;
            case "updated":
            case "date":
                if (episode.publishedAt == null) {
                    episode.publishedAt = DateParser.parseDate(text);
                }
                break;
            case CATEGORY:
                String term = attributes.get("term");
                addCategory(context, context.itemCategories, term != null ? term : text);
                break;
            case "author":
            case "creator":
                if (isBlank(context.feed.author)) {
                    context.feed.author = text;
                }
                break;
            case "name":
                if (isBlank(context.feed.author)) {
                    context.feed.author = text;
                }
                break;
            default:
                break;
        }
    }

    private static void applyEnclosure(Episode episode, String url, String type, String length) {
        if (isBlank(url) || !isBlank(episode.enclosureUrl)) {
            return;
        }
        episode.enclosureUrl = url;
        episode.mimeType = isBlank(type) ? null : type;
        if (!isBlank(length)) {
            try {
                episode.sizeBytes = Long.valueOf(length.trim());
            } catch (NumberFormatException ignored) {
                // 非法长度按未知处理
            }
        }
    }

    static void addCategory(ParseContext context, java.util.Set<String> target, String rawName) {
        if (rawName == null) {
            return;
        }
        String name = rawName.trim();
        if (name.isEmpty()) {
            return;
        }
        target.add(name);
    }

    private static boolean isDefaultRelation(String rel) {
        return rel == null || rel.isEmpty() || "alternate".equals(rel);
    }

    static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
