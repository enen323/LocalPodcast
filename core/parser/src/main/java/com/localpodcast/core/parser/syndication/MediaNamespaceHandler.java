package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.model.Episode;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * Media RSS 命名空间处理器。
 */
public final class MediaNamespaceHandler implements NamespaceHandler {

    private static final String PREFIX = "media";

    @Override
    public boolean supports(String prefix, String localName, boolean inItem) {
        return PREFIX.equals(prefix);
    }

    @Override
    public void onStart(ParseContext context, String prefix, String localName, XmlPullParser parser) {
        // 属性在 onEnd 中统一处理
    }

    @Override
    public void onEnd(ParseContext context, String prefix, String localName, String text,
                      Map<String, String> attributes) {
        if (!context.inItem || context.episode == null) {
            return;
        }
        Episode episode = context.episode;
        switch (localName) {
            case "content": {
                String url = attributes.get("url");
                if (SyndicationCoreHandler.isBlank(url)
                        || !SyndicationCoreHandler.isBlank(episode.enclosureUrl)) {
                    return;
                }
                episode.enclosureUrl = url;
                String type = attributes.get("type");
                episode.mimeType = SyndicationCoreHandler.isBlank(type) ? null : type;
                String fileSize = attributes.get("fileSize");
                if (!SyndicationCoreHandler.isBlank(fileSize)) {
                    try {
                        episode.sizeBytes = Long.valueOf(fileSize.trim());
                    } catch (NumberFormatException ignored) {
                        // 非法长度按未知处理
                    }
                }
                break;
            }
            case "thumbnail": {
                String url = attributes.get("url");
                if (!SyndicationCoreHandler.isBlank(url)
                        && SyndicationCoreHandler.isBlank(episode.imageUrl)) {
                    episode.imageUrl = url;
                }
                break;
            }
            case "description": {
                if (SyndicationCoreHandler.isBlank(episode.description)) {
                    episode.description = text;
                }
                break;
            }
            default:
                break;
        }
    }
}
