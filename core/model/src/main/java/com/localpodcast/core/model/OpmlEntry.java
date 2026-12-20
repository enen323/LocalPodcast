package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.List;

/**
 * OPML 中的一条订阅记录。
 */
public class OpmlEntry {

    /** 订阅标题。 */
    public String title;

    /** 订阅地址（xmlUrl）。 */
    public String xmlUrl;

    /** 站点主页（htmlUrl）。 */
    public String htmlUrl;

    /** 分类（可多级，用 {@code /} 分隔）。 */
    public final List<String> categories = new ArrayList<>();
}
