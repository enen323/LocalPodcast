package com.localpodcast.core.parser.xml;

import org.xmlpull.v1.XmlPullParser;

/**
 * XmlPullParser 创建工具。
 *
 * <p>统一使用平台实现（Android 上为 {@code android.util.Xml#newPullParser()}，即框架内置的 KXml2），
 * 并关闭命名空间处理：解析器按“前缀 + 元素名”分发，未声明前缀的脏数据也不会导致解析失败。
 */
public final class XmlParsers {

    private XmlParsers() {
    }

    /** 创建一个不处理命名空间前缀的解析器。 */
    public static XmlPullParser newParser() {
        XmlPullParser parser = android.util.Xml.newPullParser();
        try {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        } catch (Exception ignored) {
            // 忽略：部分实现不支持关闭命名空间处理
        }
        return parser;
    }
}
