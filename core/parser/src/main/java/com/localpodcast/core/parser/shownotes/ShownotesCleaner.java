package com.localpodcast.core.parser.shownotes;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * shownotes（剧集正文）清洗器。
 *
 * <p>白名单保留段落、列表、链接与图片；移除 script/style/iframe 与所有 {@code on*}
 * 事件属性；过滤 {@code javascript:} 等危险链接；并识别时间戳链接（{@code 00:12:30}
 * 或 {@code 12:30}）以便跳转到对应播放位置。
 */
public final class ShownotesCleaner {

    /** 时间戳链接使用的协议前缀。 */
    public static final String TIMESTAMP_SCHEME = "localpodcast-time";

    /** 时间戳链接的协议分隔符。 */
    public static final String TIMESTAMP_SCHEME_SEPARATOR = "://";

    /** 时间戳文本：可选小时 + 分钟 + 秒。 */
    private static final Pattern TIMESTAMP_PATTERN =
            Pattern.compile("(?<!\\d)(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{1,2})(?!\\d)");

    /** 危险元素：直接移除（含其内容）。 */
    private static final String DANGEROUS_TAGS = "script, style, iframe, object, embed, form, "
            + "input, button, textarea, select, option, link, meta, base, noscript, applet";

    /** 危险协议前缀。 */
    private static final String[] DANGEROUS_PROTOCOLS = {"javascript:", "vbscript:", "data:", "file:"};

    private ShownotesCleaner() {
    }

    /**
     * 清洗并解析 shownotes。
     *
     * @param html 原始 HTML，可为 null
     * @return 清洗结果（html 为空时返回空内容）
     */
    public static ShownotesContent clean(String html) {
        if (html == null || html.trim().isEmpty()) {
            return new ShownotesContent("", new ArrayList<>(), new ArrayList<>());
        }
        Document dirty = Jsoup.parse(html);
        dirty.outputSettings().prettyPrint(false);
        removeDangerousElements(dirty);
        removeEventAttributes(dirty);
        removeDangerousLinks(dirty);

        Document.OutputSettings outputSettings = new Document.OutputSettings();
        outputSettings.prettyPrint(false);
        String cleanedHtml = Jsoup.clean(dirty.body().html(), "", buildSafelist(), outputSettings);

        List<TimestampLink> timestampLinks = new ArrayList<>();
        Document annotated = Jsoup.parse(cleanedHtml);
        annotated.outputSettings().prettyPrint(false);
        annotateTimestampLinks(annotated, timestampLinks);

        Set<String> images = new LinkedHashSet<>();
        for (Element image : annotated.select("img[src]")) {
            String src = image.attr("src").trim();
            if (!src.isEmpty()) {
                images.add(src);
            }
        }
        return new ShownotesContent(annotated.body().html(), new ArrayList<>(images), timestampLinks);
    }

    /**
     * 只做白名单清洗，不识别时间戳链接。
     */
    public static String cleanHtml(String html) {
        return clean(html).getHtml();
    }

    /**
     * 解析时间戳文本。
     *
     * @param text 待解析文本，例如 {@code 00:12:30}、{@code 12:30}
     * @return 对应毫秒数；不是合法时间戳时返回 null
     */
    public static Long parseTimestamp(String text) {
        if (text == null) {
            return null;
        }
        Matcher matcher = TIMESTAMP_PATTERN.matcher(text.trim());
        if (!matcher.find()) {
            return null;
        }
        long hours = 0L;
        long minutes;
        long seconds;
        if (matcher.group(1) == null) {
            minutes = Long.parseLong(matcher.group(2));
            seconds = Long.parseLong(matcher.group(3));
        } else {
            hours = Long.parseLong(matcher.group(1));
            minutes = Long.parseLong(matcher.group(2));
            seconds = Long.parseLong(matcher.group(3));
        }
        if (minutes > 59L || seconds > 59L) {
            return null;
        }
        return (hours * 3600L + minutes * 60L + seconds) * 1000L;
    }

    /**
     * 构造时间戳链接地址。
     */
    public static String timestampUri(long positionMs) {
        return TIMESTAMP_SCHEME + TIMESTAMP_SCHEME_SEPARATOR + positionMs;
    }

    /**
     * 从时间戳链接地址解析播放位置。
     *
     * @return 播放位置（毫秒）；不是时间戳地址时返回 null
     */
    public static Long parseTimestampUri(String uri) {
        if (uri == null || !uri.startsWith(TIMESTAMP_SCHEME + TIMESTAMP_SCHEME_SEPARATOR)) {
            return null;
        }
        try {
            return Long.parseLong(uri.substring(
                    TIMESTAMP_SCHEME.length() + TIMESTAMP_SCHEME_SEPARATOR.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void removeDangerousElements(Document document) {
        document.select(DANGEROUS_TAGS).remove();
    }

    private static void removeEventAttributes(Document document) {
        for (Element element : document.getAllElements()) {
            List<Attribute> attributes = new ArrayList<>();
            for (Attribute attribute : element.attributes()) {
                attributes.add(attribute);
            }
            for (Attribute attribute : attributes) {
                String name = attribute.getKey().toLowerCase(Locale.ROOT);
                if (name.startsWith("on")) {
                    element.removeAttr(attribute.getKey());
                }
            }
        }
    }

    private static void removeDangerousLinks(Document document) {
        for (Element element : document.select("[href], [src]")) {
            List<Attribute> attributes = new ArrayList<>();
            for (Attribute attribute : element.attributes()) {
                attributes.add(attribute);
            }
            for (Attribute attribute : attributes) {
                String name = attribute.getKey().toLowerCase(Locale.ROOT);
                if (!"href".equals(name) && !"src".equals(name)) {
                    continue;
                }
                if (isDangerousUri(attribute.getValue())) {
                    element.removeAttr(attribute.getKey());
                }
            }
        }
    }

    private static boolean isDangerousUri(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", "")
                .replace("&#0;", "");
        for (String protocol : DANGEROUS_PROTOCOLS) {
            if (normalized.startsWith(protocol)) {
                return true;
            }
        }
        return false;
    }

    private static void annotateTimestampLinks(Document document, List<TimestampLink> timestampLinks) {
        for (Element anchor : document.select("a")) {
            String text = anchor.text();
            Long position = parseTimestamp(text);
            if (position == null) {
                position = parseFragmentTimestamp(anchor.attr("href"));
            }
            if (position == null) {
                continue;
            }
            String label = text.trim().isEmpty() ? anchor.attr("href") : text.trim();
            anchor.attr("href", timestampUri(position));
            timestampLinks.add(new TimestampLink(label, position));
        }
    }

    /**
     * 解析链接地址里的时间戳片段，例如 {@code #t=12:30} 或 {@code #t=750}（秒）。
     */
    private static Long parseFragmentTimestamp(String href) {
        if (href == null) {
            return null;
        }
        int index = href.indexOf("#t=");
        if (index < 0) {
            return null;
        }
        String fragment = href.substring(index + 3).trim();
        if (fragment.isEmpty()) {
            return null;
        }
        int end = fragment.length();
        for (int i = 0; i < fragment.length(); i++) {
            char c = fragment.charAt(i);
            if (!Character.isDigit(c) && c != ':') {
                end = i;
                break;
            }
        }
        fragment = fragment.substring(0, end);
        if (fragment.indexOf(':') >= 0) {
            return parseTimestamp(fragment);
        }
        try {
            return Long.parseLong(fragment) * 1000L;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Safelist buildSafelist() {
        return new Safelist()
                .addTags("p", "br", "hr", "div", "span", "strong", "em", "b", "i", "u", "s", "ul", "ol",
                        "li", "blockquote", "pre", "code", "h1", "h2", "h3", "h4", "h5", "h6",
                        "figure", "figcaption", "small", "sup", "sub", "a", "img",
                        "table", "thead", "tbody", "tr", "td", "th")
                .addAttributes("a", "href", "title")
                .addAttributes("img", "src", "alt", "title")
                .addAttributes(":all", "title");
    }
}
