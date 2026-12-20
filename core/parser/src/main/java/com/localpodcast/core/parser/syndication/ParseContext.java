package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.SkippedItem;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 解析过程中的可变上下文。
 *
 * <p>频道级字段写入 {@link #feed}，剧集级字段写入 {@link #episode}；分类按层级合并到
 * {@link #categories}（频道级与剧集级最终都随订阅保存）。
 */
public final class ParseContext {

    /** 订阅元数据。 */
    public final Feed feed = new Feed();

    /** 当前剧集，频道级时为 null。 */
    public Episode episode;

    /** 当前是否在剧集内部。 */
    public boolean inItem;

    /** 文档是否为 Atom（根元素 {@code feed}）。 */
    public boolean atomDocument;

    /** 已解析到的剧集序号（0 基）。 */
    public int itemIndex = -1;

    /** RSS 标准封面（{@code <image><url>}、Atom {@code <icon>}）。 */
    public String rssImageUrl;

    /** iTunes 封面（{@code itunes:image}），仅在没有 RSS 封面时使用。 */
    public String itunesImageUrl;

    /** 订阅级分类（频道分类 + 成功解析的剧集分类）。 */
    public final Set<String> categories = new LinkedHashSet<>();

    /** 当前剧集的分类。 */
    public final Set<String> itemCategories = new LinkedHashSet<>();

    /** iTunes 嵌套分类的层级栈（每次解析独立，处理器保持无状态）。 */
    public final Deque<String> itunesCategoryPath = new ArrayDeque<>();

    /** 被跳过的条目。 */
    public final List<SkippedItem> skippedItems = new ArrayList<>();

    /** 是否处于频道封面（{@code <image>}）内部。 */
    public boolean inChannelImage;

    /** 记录一条被跳过的剧集。 */
    public void skip(String identifier, String reason) {
        skippedItems.add(new SkippedItem(itemIndex, identifier, reason));
    }
}
