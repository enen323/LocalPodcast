package com.localpodcast.core.parser.syndication;

import org.xmlpull.v1.XmlPullParser;

import java.util.Map;

/**
 * 命名空间处理器。
 *
 * <p>解析器按“前缀 + 元素名”把元素分发给对应处理器：处理器在 {@link #onStart} 中读取属性，
 * 在 {@link #onEnd} 中取得元素文本与属性；未知前缀或未知元素直接忽略。
 */
public interface NamespaceHandler {

    /**
     * 是否处理该元素。
     *
     * @param prefix    命名空间前缀（无前缀为空串）
     * @param localName 去掉前缀后的元素名
     * @param inItem    当前是否处于剧集内部
     */
    boolean supports(String prefix, String localName, boolean inItem);

    /**
     * 元素开始时回调，可读取属性。
     */
    void onStart(ParseContext context, String prefix, String localName, XmlPullParser parser);

    /**
     * 元素结束时回调。
     *
     * @param text       元素文本（已 trim）
     * @param attributes 元素属性
     */
    void onEnd(ParseContext context, String prefix, String localName, String text,
               Map<String, String> attributes);
}
