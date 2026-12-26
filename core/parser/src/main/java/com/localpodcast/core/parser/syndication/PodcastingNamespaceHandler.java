package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.model.Episode;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * Podcasting 2.0 命名空间处理器：章节、字幕与备用媒体源（alternateEnclosure）。
 */
public final class PodcastingNamespaceHandler implements NamespaceHandler {

    private static final String PREFIX = "podcast";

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
            case "chapters": {
                String url = attributes.get("url");
                if (!SyndicationCoreHandler.isBlank(url)) {
                    episode.chaptersUrl = url.trim();
                }
                break;
            }
            case "transcript": {
                String url = attributes.get("url");
                if (!SyndicationCoreHandler.isBlank(url)) {
                    episode.transcriptUrl = url.trim();
                    String type = attributes.get("type");
                    episode.transcriptType = SyndicationCoreHandler.isBlank(type) ? null : type.trim();
                }
                break;
            }
            case "alternateEnclosure": {
                // Podcasting 2.0 中地址位于元素文本，类型与长度位于属性
                if (SyndicationCoreHandler.isBlank(text)) {
                    return;
                }
                episode.alternateUrl = text.trim();
                String type = attributes.get("type");
                episode.alternateMimeType = SyndicationCoreHandler.isBlank(type) ? null : type.trim();
                break;
            }
            default:
                break;
        }
    }
}
