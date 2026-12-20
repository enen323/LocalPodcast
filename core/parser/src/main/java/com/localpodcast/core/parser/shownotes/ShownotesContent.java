package com.localpodcast.core.parser.shownotes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 清洗后的 shownotes 内容。
 *
 * <p>{@code html} 是可直接渲染的安全 HTML；{@code imageUrls} 是需要单独加载的图片；
 * {@code timestampLinks} 是识别出的时间戳链接。
 */
public final class ShownotesContent {

    private final String html;
    private final List<String> imageUrls;
    private final List<TimestampLink> timestampLinks;

    public ShownotesContent(String html, List<String> imageUrls, List<TimestampLink> timestampLinks) {
        this.html = html == null ? "" : html;
        this.imageUrls = imageUrls == null
                ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(imageUrls));
        this.timestampLinks = timestampLinks == null
                ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(timestampLinks));
    }

    /** 清洗后的 HTML。 */
    public String getHtml() {
        return html;
    }

    /** 图片地址列表（保持原文顺序，去重）。 */
    public List<String> getImageUrls() {
        return imageUrls;
    }

    /** 时间戳链接列表。 */
    public List<TimestampLink> getTimestampLinks() {
        return timestampLinks;
    }

    /** 是否没有可展示内容。 */
    public boolean isEmpty() {
        return html.trim().isEmpty() && imageUrls.isEmpty();
    }
}
