package com.localpodcast.core.model.knowledge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 播客知识卡片：单期节目的摘要、自动章节与提取出的关键词 / 人物 / 书籍 / 链接。
 */
public final class KnowledgeCard {

    /** 来源：基于转写文本生成。 */
    public static final String SOURCE_TRANSCRIPT = "TRANSCRIPT";

    /** 来源：无转写时基于 shownotes 降级生成（无时间戳章节）。 */
    public static final String SOURCE_SHOWNOTES = "SHOWNOTES";

    /** 每张卡片的标签（关键词）数量上限。 */
    public static final int MAX_KEYWORDS = 9;

    private final long episodeId;
    private final long feedId;
    private final String episodeTitle;
    private final String feedTitle;
    private final String summary;
    private final List<String> keywords;
    private final List<String> persons;
    private final List<String> books;
    private final List<KnowledgeLink> links;
    private final List<KnowledgeChapter> chapters;
    private final long generatedAt;
    private final String source;

    public KnowledgeCard(long episodeId, long feedId, String episodeTitle, String feedTitle,
                         String summary, List<String> keywords, List<String> persons,
                         List<String> books, List<KnowledgeLink> links,
                         List<KnowledgeChapter> chapters, long generatedAt, String source) {
        this.episodeId = episodeId;
        this.feedId = feedId;
        this.episodeTitle = episodeTitle == null ? "" : episodeTitle;
        this.feedTitle = feedTitle == null ? "" : feedTitle;
        this.summary = summary == null ? "" : summary;
        this.keywords = immutableKeywords(keywords);
        this.persons = immutable(persons);
        this.books = immutable(books);
        this.links = immutable(links);
        this.chapters = immutable(chapters);
        this.generatedAt = generatedAt;
        this.source = source == null ? SOURCE_SHOWNOTES : source;
    }

    private static <T> List<T> immutable(List<T> values) {
        return values == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(values));
    }

    private static List<String> immutableKeywords(List<String> values) {
        if (values == null || values.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> limited = values.size() > MAX_KEYWORDS
                ? values.subList(0, MAX_KEYWORDS) : values;
        return Collections.unmodifiableList(new ArrayList<>(limited));
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public long getFeedId() {
        return feedId;
    }

    public String getEpisodeTitle() {
        return episodeTitle;
    }

    public String getFeedTitle() {
        return feedTitle;
    }

    public String getSummary() {
        return summary;
    }

    public List<String> getKeywords() {
        return keywords;
    }

    public List<String> getPersons() {
        return persons;
    }

    public List<String> getBooks() {
        return books;
    }

    public List<KnowledgeLink> getLinks() {
        return links;
    }

    public List<KnowledgeChapter> getChapters() {
        return chapters;
    }

    public long getGeneratedAt() {
        return generatedAt;
    }

    public String getSource() {
        return source;
    }

    /** 是否由转写文本生成（自动章节时间戳仅在此时可靠）。 */
    public boolean hasTranscript() {
        return SOURCE_TRANSCRIPT.equals(source);
    }
}
