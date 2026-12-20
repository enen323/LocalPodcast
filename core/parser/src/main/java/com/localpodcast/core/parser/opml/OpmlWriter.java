package com.localpodcast.core.parser.opml;

import com.localpodcast.core.model.OpmlEntry;

import java.util.List;

/**
 * OPML 2.0 生成器。
 *
 * <p>生成的文档可被本应用再次解析，且订阅地址集合与导出前一致。
 */
public final class OpmlWriter {

    private OpmlWriter() {
    }

    /**
     * 生成 OPML 2.0 文本。
     */
    public static String write(List<OpmlEntry> entries) {
        String nl = System.lineSeparator();
        StringBuilder builder = new StringBuilder();
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>").append(nl);
        builder.append("<opml version=\"2.0\">").append(nl);
        builder.append("  <head>").append(nl);
        builder.append("    <title>本地播客订阅</title>").append(nl);
        builder.append("  </head>").append(nl);
        builder.append("  <body>").append(nl);
        if (entries != null) {
            for (OpmlEntry entry : entries) {
                if (entry == null || entry.xmlUrl == null || entry.xmlUrl.trim().isEmpty()) {
                    continue;
                }
                String title = entry.title == null ? entry.xmlUrl : entry.title;
                builder.append("    <outline");
                appendAttribute(builder, "text", title);
                appendAttribute(builder, "title", title);
                builder.append(" type=\"rss\"");
                appendAttribute(builder, "xmlUrl", entry.xmlUrl.trim());
                if (entry.htmlUrl != null && !entry.htmlUrl.trim().isEmpty()) {
                    appendAttribute(builder, "htmlUrl", entry.htmlUrl.trim());
                }
                if (entry.categories != null && !entry.categories.isEmpty()) {
                    appendAttribute(builder, "category", String.join(",", entry.categories));
                }
                builder.append("/>").append(nl);
            }
        }
        builder.append("  </body>").append(nl);
        builder.append("</opml>").append(nl);
        return builder.toString();
    }

    private static void appendAttribute(StringBuilder builder, String name, String value) {
        if (value == null) {
            return;
        }
        builder.append(' ').append(name).append("=\"").append(escape(value)).append('"');
    }

    /** XML 属性值转义。 */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&':
                    builder.append("&amp;");
                    break;
                case '<':
                    builder.append("&lt;");
                    break;
                case '>':
                    builder.append("&gt;");
                    break;
                case '"':
                    builder.append("&quot;");
                    break;
                case '\'':
                    builder.append("&apos;");
                    break;
                default:
                    builder.append(c);
                    break;
            }
        }
        return builder.toString();
    }
}
