package com.localpodcast.core.parser;

/**
 * 测试用订阅源样本。
 */
public final class Fixtures {

    private Fixtures() {
    }

    /** 标准 RSS 2.0 样本：含 channel 元数据、封面、命名空间与两条 item。 */
    public static final String RSS = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
            + "<rss version=\"2.0\""
            + " xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\""
            + " xmlns:content=\"http://purl.org/rss/1.0/modules/content/\""
            + " xmlns:media=\"http://search.yahoo.com/mrss/\""
            + " xmlns:podcast=\"https://podcastindex.org/namespace/1.0\""
            + " xmlns:dc=\"http://purl.org/dc/elements/1.1/\">"
            + "<channel>"
            + "<title>示例播客</title>"
            + "<link>https://example.com/</link>"
            + "<description>示例订阅简介</description>"
            + "<language>zh-CN</language>"
            + "<itunes:author>示例作者</itunes:author>"
            + "<itunes:category text=\"科技\"/>"
            + "<itunes:category text=\"科技\"><itunes:category text=\"软件开发\"/></itunes:category>"
            + "<itunes:image href=\"https://example.com/itunes-cover.jpg\"/>"
            + "<image><url>https://example.com/cover.jpg</url>"
            + "<title>封面标题</title><link>https://example.com/home</link></image>"
            + "<item>"
            + "<title>第一期</title>"
            + "<link>https://example.com/ep1</link>"
            + "<guid isPermaLink=\"false\">ep-001</guid>"
            + "<pubDate>Tue, 03 Jun 2008 11:05:30 GMT</pubDate>"
            + "<enclosure url=\"https://example.com/ep1.mp3\" type=\"audio/mpeg\" length=\"12345\"/>"
            + "<itunes:duration>01:02:03</itunes:duration>"
            + "<description><![CDATA[<p>第一期简介</p>]]></description>"
            + "<content:encoded><![CDATA[<p>第一期正文</p>]]></content:encoded>"
            + "<dc:creator>作者甲</dc:creator>"
            + "<category>科技</category>"
            + "</item>"
            + "<item>"
            + "<title>第二期</title>"
            + "<link>https://example.com/ep2</link>"
            + "<guid isPermaLink=\"false\">ep-002</guid>"
            + "<pubDate>Wed, 04 Jun 2008 11:05:30 GMT</pubDate>"
            + "<enclosure url=\"https://example.com/ep2.mp3\" type=\"audio/mpeg\" length=\"222\"/>"
            + "<itunes:duration>PT30M</itunes:duration>"
            + "<description>第二期简介 &amp; 补充</description>"
            + "<podcast:chapters url=\"https://example.com/ep2/chapters.json\" type=\"application/json+chapters\"/>"
            + "<podcast:transcript url=\"https://example.com/ep2/ep2.vtt\" type=\"text/vtt\"/>"
            + "<podcast:alternateEnclosure type=\"application/x-mpegURL\" length=\"9999\">"
            + "https://example.com/ep2/master.m3u8</podcast:alternateEnclosure>"
            + "<media:thumbnail url=\"https://example.com/ep2.jpg\"/>"
            + "</item>"
            + "</channel></rss>";

    /** 标准 Atom 1.0 样本。 */
    public static final String ATOM = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
            + "<feed xmlns=\"http://www.w3.org/2005/Atom\">"
            + "<title>Atom 示例</title>"
            + "<subtitle>Atom 简介</subtitle>"
            + "<id>urn:uuid:feed-1</id>"
            + "<updated>2024-01-02T03:04:05Z</updated>"
            + "<link rel=\"alternate\" href=\"https://atom.example.com/\"/>"
            + "<link rel=\"self\" href=\"https://atom.example.com/feed.xml\"/>"
            + "<icon>https://atom.example.com/icon.png</icon>"
            + "<author><name>Atom 作者</name></author>"
            + "<entry>"
            + "<title>Atom 第一期</title>"
            + "<id>urn:uuid:entry-1</id>"
            + "<link rel=\"alternate\" href=\"https://atom.example.com/ep1\"/>"
            + "<link rel=\"enclosure\" type=\"audio/mpeg\" length=\"999\""
            + " href=\"https://atom.example.com/ep1.mp3\"/>"
            + "<published>2024-01-01T10:00:00Z</published>"
            + "<updated>2024-01-01T10:00:00Z</updated>"
            + "<summary>Atom 摘要</summary>"
            + "<content type=\"html\">&lt;p&gt;Atom 正文&lt;/p&gt;</content>"
            + "<category term=\"科技\"/>"
            + "</entry>"
            + "<entry>"
            + "<title>Atom 第二期</title>"
            + "<id>urn:uuid:entry-2</id>"
            + "<link rel=\"enclosure\" type=\"video/mp4\" length=\"888\""
            + " href=\"https://atom.example.com/ep2.mp4\"/>"
            + "<published>2024-01-02T10:00:00Z</published>"
            + "<summary>Atom 摘要 2</summary>"
            + "</entry>"
            + "</feed>";

    /**
     * 生成包含指定条目数量的 RSS 样本；{@code brokenIndex} 位置的条目缺少标题（畸形条目）。
     */
    public static String rssWithItems(int itemCount, int brokenIndex) {
        StringBuilder builder = new StringBuilder();
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<rss version=\"2.0\"><channel><title>批量播客</title>")
                .append("<link>https://batch.example.com/</link>");
        for (int i = 0; i < itemCount; i++) {
            builder.append("<item>");
            if (i != brokenIndex) {
                builder.append("<title>").append("第").append(i + 1).append("期</title>");
            }
            builder.append("<guid isPermaLink=\"false\">batch-").append(i).append("</guid>")
                    .append("<pubDate>Tue, 03 Jun 2008 11:05:30 GMT</pubDate>")
                    .append("<enclosure url=\"https://batch.example.com/").append(i)
                    .append(".mp3\" type=\"audio/mpeg\" length=\"1\"/>")
                    .append("<itunes:duration>00:01:00</itunes:duration>")
                    .append("</item>");
        }
        builder.append("</channel></rss>");
        return builder.toString();
    }
}
