package com.localpodcast.core.parser.opml;

import com.localpodcast.core.model.OpmlEntry;
import com.localpodcast.core.parser.xml.XmlParsers;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * OPML 2.0 解析器。
 *
 * <p>把嵌套的 {@code outline} 展平为订阅条目：带 {@code xmlUrl} 的 outline 是一条订阅，
 * 不带 {@code xmlUrl} 的 outline 是分组，其分类会继承给子条目。
 */
public final class OpmlParser {

    /** 解析 OPML 文本。 */
    public OpmlParseResult parse(String xml) {
        if (xml == null || xml.trim().isEmpty()) {
            return OpmlParseResult.error("OPML 内容为空");
        }
        XmlPullParser parser = XmlParsers.newParser();
        List<OpmlEntry> entries = new ArrayList<>();
        Deque<List<String>> categoryStack = new ArrayDeque<>();
        boolean rootSeen = false;
        try {
            parser.setInput(new StringReader(xml));
            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    String name = parser.getName();
                    int index = name.indexOf(':');
                    String local = index < 0 ? name : name.substring(index + 1);
                    if (!rootSeen) {
                        rootSeen = true;
                        if (!"opml".equals(local)) {
                            return OpmlParseResult.error("不是 OPML 文档：根元素为 " + local);
                        }
                    } else if ("outline".equals(local)) {
                        Map<String, String> attributes = readAttributes(parser);
                        OpmlEntry entry = toEntry(attributes);
                        List<String> inherited = categoryStack.isEmpty()
                                ? new ArrayList<>() : categoryStack.peek();
                        if (entry != null) {
                            for (String category : inherited) {
                                if (!entry.categories.contains(category)) {
                                    entry.categories.add(category);
                                }
                            }
                            entries.add(entry);
                            categoryStack.push(new ArrayList<>(entry.categories));
                        } else {
                            List<String> groupCategories = new ArrayList<>(inherited);
                            addAll(groupCategories, attributes.get("category"));
                            categoryStack.push(groupCategories);
                        }
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    String name = parser.getName();
                    int index = name.indexOf(':');
                    String local = index < 0 ? name : name.substring(index + 1);
                    if ("outline".equals(local) && !categoryStack.isEmpty()) {
                        categoryStack.pop();
                    }
                }
                event = parser.next();
            }
        } catch (XmlPullParserException e) {
            return OpmlParseResult.error("OPML 不是合法 XML：" + e.getMessage());
        } catch (IOException e) {
            return OpmlParseResult.error("读取 OPML 失败：" + e.getMessage());
        } catch (RuntimeException e) {
            return OpmlParseResult.error("OPML 解析异常：" + e.getMessage());
        }
        if (!rootSeen) {
            return OpmlParseResult.error("OPML 内容为空");
        }
        return OpmlParseResult.success(entries);
    }

    private static OpmlEntry toEntry(Map<String, String> attributes) {
        String xmlUrl = attributes.get("xmlUrl");
        if (xmlUrl == null || xmlUrl.trim().isEmpty()) {
            return null;
        }
        OpmlEntry entry = new OpmlEntry();
        entry.xmlUrl = xmlUrl.trim();
        String title = attributes.get("title");
        if (title == null || title.trim().isEmpty()) {
            title = attributes.get("text");
        }
        entry.title = title == null ? entry.xmlUrl : title.trim();
        String htmlUrl = attributes.get("htmlUrl");
        entry.htmlUrl = htmlUrl == null ? null : htmlUrl.trim();
        addAll(entry.categories, attributes.get("category"));
        return entry;
    }

    private static void addAll(List<String> target, String rawCategories) {
        if (rawCategories == null) {
            return;
        }
        for (String part : rawCategories.split(",")) {
            String name = part.trim();
            if (!name.isEmpty() && !target.contains(name)) {
                target.add(name);
            }
        }
    }

    private static Map<String, String> readAttributes(XmlPullParser parser) {
        Map<String, String> attributes = new java.util.LinkedHashMap<>();
        int count = parser.getAttributeCount();
        for (int i = 0; i < count; i++) {
            attributes.put(parser.getAttributeName(i), parser.getAttributeValue(i));
        }
        return attributes;
    }
}
