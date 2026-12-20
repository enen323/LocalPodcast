package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.parser.duration.DurationParser;
import com.localpodcast.core.model.Episode;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * iTunes 命名空间处理器：时长、作者、封面与分类（含嵌套分类的完整路径）。
 */
public final class ItunesNamespaceHandler implements NamespaceHandler {

    private static final String PREFIX = "itunes";

    @Override
    public boolean supports(String prefix, String localName, boolean inItem) {
        return PREFIX.equals(prefix);
    }

    @Override
    public void onStart(ParseContext context, String prefix, String localName, XmlPullParser parser) {
        if ("category".equals(localName)) {
            context.itunesCategoryPath.push(parser.getAttributeValue(null, "text"));
        }
    }

    @Override
    public void onEnd(ParseContext context, String prefix, String localName, String text,
                      Map<String, String> attributes) {
        switch (localName) {
            case "duration": {
                Episode episode = context.episode;
                if (episode != null) {
                    episode.durationMs = DurationParser.parseDurationMs(text);
                }
                break;
            }
            case "author": {
                if (!context.inItem && SyndicationCoreHandler.isBlank(context.feed.author)) {
                    context.feed.author = text;
                }
                break;
            }
            case "summary":
            case "subtitle": {
                if (!context.inItem && SyndicationCoreHandler.isBlank(context.feed.description)) {
                    context.feed.description = text;
                } else if (context.inItem && context.episode != null
                        && SyndicationCoreHandler.isBlank(context.episode.description)) {
                    context.episode.description = text;
                }
                break;
            }
            case "title": {
                if (context.inItem && context.episode != null
                        && SyndicationCoreHandler.isBlank(context.episode.title)) {
                    context.episode.title = text;
                }
                break;
            }
            case "image": {
                String href = attributes.get("href");
                if (href != null) {
                    if (context.inItem && context.episode != null) {
                        if (SyndicationCoreHandler.isBlank(context.episode.imageUrl)) {
                            context.episode.imageUrl = href;
                        }
                    } else if (context.itunesImageUrl == null) {
                        context.itunesImageUrl = href;
                    }
                }
                break;
            }
            case "category": {
                String value = context.itunesCategoryPath.isEmpty()
                        ? null : context.itunesCategoryPath.pop();
                if (SyndicationCoreHandler.isBlank(value)) {
                    break;
                }
                StringBuilder path = new StringBuilder();
                for (String segment : context.itunesCategoryPath) {
                    if (!SyndicationCoreHandler.isBlank(segment)) {
                        path.append(segment.trim()).append('/');
                    }
                }
                path.append(value.trim());
                SyndicationCoreHandler.addCategory(context,
                        context.inItem ? context.itemCategories : context.categories, path.toString());
                break;
            }
            default:
                break;
        }
    }
}
