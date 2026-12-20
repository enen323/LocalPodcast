package com.localpodcast.core.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.ParseResult;
import com.localpodcast.core.model.SkippedItem;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * 订阅源解析单测：RSS 2.0、Atom 1.0 字段映射与容错行为。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedParserTest {

    private final FeedParser parser = new FeedParser();

    // ---------------------------------------------------------------- SUB-01

    @Test
    public void rssChannelMetadataIsMapped() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        assertTrue(result.isSuccess());
        Feed feed = result.getFeed();
        assertEquals("示例播客", feed.title);
        assertEquals("https://example.com/", feed.siteUrl);
        assertEquals("示例订阅简介", feed.description);
        assertEquals("示例作者", feed.author);
        // RSS <image> 优先于 itunes:image
        assertEquals("https://example.com/cover.jpg", feed.imageUrl);
        assertEquals("https://example.com/feed.xml", feed.url);
    }

    @Test
    public void rssImageElementIsMapped() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        // <image><url> 覆盖 itunes:image
        assertEquals("https://example.com/cover.jpg", result.getFeed().imageUrl);
    }

    @Test
    public void itunesImageIsUsedWhenRssImageIsMissing() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\" xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\">"
                + "<channel><title>仅 iTunes 封面</title>"
                + "<itunes:image href=\"https://example.com/itunes-cover.jpg\"/>"
                + "<item><title>一期</title><guid>i-1</guid></item></channel></rss>";

        ParseResult result = parser.parse(xml, "https://example.com/feed.xml");

        assertEquals("https://example.com/itunes-cover.jpg", result.getFeed().imageUrl);
    }

    @Test
    public void rssItemCountMatchesFixture() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        assertEquals(2, result.getEpisodes().size());
    }

    @Test
    public void rssItemFieldsAreMapped() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        Episode episode = result.getEpisodes().get(0);
        assertEquals("第一期", episode.title);
        assertEquals("https://example.com/ep1", episode.link);
        assertEquals("ep-001", episode.guid);
        assertEquals("https://example.com/ep1.mp3", episode.enclosureUrl);
        assertEquals("audio/mpeg", episode.mimeType);
        assertEquals(Long.valueOf(12345L), episode.sizeBytes);
        assertEquals(Long.valueOf(3_723_000L), episode.durationMs);
        Long expectedPublished = Instant.parse("2008-06-03T11:05:30Z").toEpochMilli();
        assertEquals(expectedPublished, Long.valueOf(episode.publishedAt));
        assertTrue(episode.description.contains("第一期简介"));
        assertTrue(episode.contentHtml.contains("第一期正文"));
        assertTrue(episode.isPlayable());
        assertEquals(MediaKind.AUDIO, episode.mediaKind);
    }

    @Test
    public void rssHtmlEntitiesAreDecoded() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        Episode episode = result.getEpisodes().get(1);
        assertTrue(episode.description.contains("&"));
        assertFalse(episode.description.contains("&amp;"));
    }

    @Test
    public void podcastingNamespaceFieldsAreMapped() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        Episode episode = result.getEpisodes().get(1);
        assertEquals("https://example.com/ep2/chapters.json", episode.chaptersUrl);
        assertEquals("https://example.com/ep2/ep2.vtt", episode.transcriptUrl);
        assertEquals("text/vtt", episode.transcriptType);
        assertEquals("https://example.com/ep2/master.m3u8", episode.alternateUrl);
        assertEquals("application/x-mpegURL", episode.alternateMimeType);
        assertEquals("https://example.com/ep2.jpg", episode.imageUrl);
        assertEquals(Long.valueOf(1_800_000L), episode.durationMs);
    }

    // ---------------------------------------------------------------- SUB-02

    @Test
    public void atomFeedMetadataIsMapped() {
        ParseResult result = parser.parse(Fixtures.ATOM, "https://atom.example.com/feed.xml");

        assertTrue(result.isSuccess());
        Feed feed = result.getFeed();
        assertEquals("Atom 示例", feed.title);
        assertEquals("Atom 简介", feed.description);
        assertEquals("https://atom.example.com/", feed.siteUrl);
        assertEquals("https://atom.example.com/icon.png", feed.imageUrl);
        assertEquals("Atom 作者", feed.author);
    }

    @Test
    public void atomEntryIsMapped() {
        ParseResult result = parser.parse(Fixtures.ATOM, "https://atom.example.com/feed.xml");

        assertEquals(2, result.getEpisodes().size());
        Episode episode = result.getEpisodes().get(0);
        assertEquals("Atom 第一期", episode.title);
        assertEquals("urn:uuid:entry-1", episode.guid);
        assertEquals("https://atom.example.com/ep1", episode.link);
        assertEquals("https://atom.example.com/ep1.mp3", episode.enclosureUrl);
        assertEquals("audio/mpeg", episode.mimeType);
        assertEquals(Long.valueOf(999L), episode.sizeBytes);
        Long expectedPublished = Instant.parse("2024-01-01T10:00:00Z").toEpochMilli();
        assertEquals(expectedPublished, Long.valueOf(episode.publishedAt));
        assertTrue(episode.description.contains("Atom 摘要"));
        assertTrue(episode.contentHtml.contains("Atom 正文"));
    }

    @Test
    public void atomVideoEnclosureIsDetected() {
        ParseResult result = parser.parse(Fixtures.ATOM, "https://atom.example.com/feed.xml");

        Episode episode = result.getEpisodes().get(1);
        assertEquals(MediaKind.VIDEO, episode.mediaKind);
    }

    // ---------------------------------------------------------------- SUB-04

    @Test
    public void malformedItemIsSkippedAndOthersAreParsed() {
        ParseResult result = parser.parse(Fixtures.rssWithItems(20, 6), "https://batch.example.com/feed.xml");

        assertTrue(result.isSuccess());
        assertEquals(19, result.getEpisodes().size());
        List<SkippedItem> skipped = result.getSkippedItems();
        assertEquals(1, skipped.size());
        assertEquals(6, skipped.get(0).index);
        assertNotNull(skipped.get(0).reason);
    }

    @Test
    public void unknownTagsAreIgnored() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\" xmlns:unknown=\"http://example.com/unknown\">"
                + "<channel><title>未知标签播客</title>"
                + "<unknown:foo bar=\"baz\">忽略我</unknown:foo>"
                + "<item><title>一期</title><unknown:bar>x</unknown:bar>"
                + "<guid>u-1</guid>"
                + "<enclosure url=\"https://example.com/1.mp3\" type=\"audio/mpeg\"/>"
                + "</item></channel></rss>";

        ParseResult result = parser.parse(xml, "https://example.com/feed.xml");

        assertTrue(result.isSuccess());
        assertEquals("未知标签播客", result.getFeed().title);
        assertEquals(1, result.getEpisodes().size());
        assertEquals("一期", result.getEpisodes().get(0).title);
    }

    @Test
    public void episodeWithoutEnclosureIsKeptButNotPlayable() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\"><channel><title>无媒体播客</title>"
                + "<item><title>一期</title><guid>g-1</guid>"
                + "<description>只有文字</description></item></channel></rss>";

        ParseResult result = parser.parse(xml, "https://example.com/feed.xml");

        assertTrue(result.isSuccess());
        assertEquals(1, result.getEpisodes().size());
        Episode episode = result.getEpisodes().get(0);
        assertNull(episode.enclosureUrl);
        assertFalse(episode.isPlayable());
        assertTrue(result.getSkippedItems().isEmpty());
    }

    @Test
    public void utf8EncodedFeedIsDecoded() {
        byte[] bytes = Fixtures.RSS.getBytes(StandardCharsets.UTF_8);

        ParseResult result = parser.parse(bytes, "https://example.com/feed.xml");

        assertTrue(result.isSuccess());
        assertEquals("示例播客", result.getFeed().title);
        assertEquals("第一期", result.getEpisodes().get(0).title);
    }

    @Test
    public void latin1EncodedFeedIsDecodedByDeclaration() {
        String xml = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?>"
                + "<rss version=\"2.0\"><channel><title>Caf\u00e9 Latin</title>"
                + "<item><title>\u00c9pisode</title><guid>l-1</guid></item></channel></rss>";
        byte[] bytes = xml.getBytes(StandardCharsets.ISO_8859_1);

        ParseResult result = parser.parse(bytes, "https://example.com/feed.xml");

        assertTrue(result.isSuccess());
        assertEquals("Caf\u00e9 Latin", result.getFeed().title);
        assertEquals("\u00c9pisode", result.getEpisodes().get(0).title);
    }

    @Test
    public void brokenXmlReturnsErrorResult() {
        ParseResult result = parser.parse("<rss><channel><title>未闭合", "https://example.com/feed.xml");

        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
        assertTrue(result.getEpisodes().isEmpty());
    }

    @Test
    public void emptyContentReturnsErrorResult() {
        ParseResult result = parser.parse("", "https://example.com/feed.xml");

        assertFalse(result.isSuccess());
    }

    // ------------------------------------------------------- 去重与稳定标识

    @Test
    public void missingGuidIsSynthesizedFromEnclosureAndPublishTime() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\"><channel><title>无 guid</title>"
                + "<item><title>一期</title>"
                + "<enclosure url=\"https://example.com/1.mp3\" type=\"audio/mpeg\"/>"
                + "<pubDate>Tue, 03 Jun 2008 11:05:30 GMT</pubDate></item></channel></rss>";

        ParseResult first = parser.parse(xml, "https://example.com/feed.xml");
        ParseResult second = parser.parse(xml, "https://example.com/feed.xml");

        String guid = first.getEpisodes().get(0).guid;
        assertNotNull(guid);
        assertTrue(guid.startsWith("synth:"));
        assertEquals(guid, second.getEpisodes().get(0).guid);
    }

    @Test
    public void differentPublishTimeProducesDifferentSynthesizedGuid() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\"><channel><title>无 guid</title>"
                + "<item><title>一期</title>"
                + "<enclosure url=\"https://example.com/1.mp3\" type=\"audio/mpeg\"/>"
                + "<pubDate>Tue, 03 Jun 2008 11:05:30 GMT</pubDate></item>"
                + "<item><title>二期</title>"
                + "<enclosure url=\"https://example.com/2.mp3\" type=\"audio/mpeg\"/>"
                + "<pubDate>Wed, 04 Jun 2008 11:05:30 GMT</pubDate></item></channel></rss>";

        ParseResult result = parser.parse(xml, "https://example.com/feed.xml");

        String first = result.getEpisodes().get(0).guid;
        String second = result.getEpisodes().get(1).guid;
        assertFalse(first.equals(second));
    }

    // ---------------------------------------------------------------- SUB-11

    @Test
    public void categoriesAreDeduplicatedAndKeepFullPath() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        List<String> categories = result.getFeed().categories;
        assertTrue(categories.contains("科技"));
        assertTrue(categories.contains("科技/软件开发"));
        assertEquals(2, categories.size());
    }

    @Test
    public void feedWithoutCategoryHasEmptyCategoryList() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\"><channel><title>无分类</title>"
                + "<item><title>一期</title><guid>c-1</guid></item></channel></rss>";

        ParseResult result = parser.parse(xml, "https://example.com/feed.xml");

        assertTrue(result.getFeed().categories.isEmpty());
        assertTrue(result.getFeed().isUncategorized());
    }

    @Test
    public void atomEntryCategoryIsMergedIntoFeedCategories() {
        ParseResult result = parser.parse(Fixtures.ATOM, "https://atom.example.com/feed.xml");

        assertTrue(result.getFeed().categories.contains("科技"));
    }

    // ------------------------------------------------------- 视频源识别容错

    @Test
    public void videoEnclosureIsMarkedAsVideo() {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<rss version=\"2.0\"><channel><title>视频播客</title>"
                + "<item><title>视频一期</title><guid>v-1</guid>"
                + "<enclosure url=\"https://example.com/1.mp4\" type=\"video/mp4\" length=\"10\"/>"
                + "</item></channel></rss>";

        ParseResult result = parser.parse(xml, "https://example.com/feed.xml");

        Episode episode = result.getEpisodes().get(0);
        assertEquals(MediaKind.VIDEO, episode.mediaKind);
        assertEquals("video/mp4", episode.mimeType);
    }

    @Test
    public void audioEnclosureWithAlternateVideoKeepsAudioAsDefault() {
        ParseResult result = parser.parse(Fixtures.RSS, "https://example.com/feed.xml");

        Episode episode = result.getEpisodes().get(1);
        assertEquals(MediaKind.AUDIO, episode.mediaKind);
        assertEquals("https://example.com/ep2.mp3", episode.enclosureUrl);
        assertEquals("https://example.com/ep2/master.m3u8", episode.alternateUrl);
    }

    @Test
    public void unknownEncodingFallsBackToUtf8() {
        Charset latin1 = StandardCharsets.ISO_8859_1;
        byte[] bytes = Fixtures.RSS.getBytes(latin1);

        ParseResult result = parser.parse(bytes, "https://example.com/feed.xml");

        assertTrue(result.isSuccess());
        assertEquals(2, result.getEpisodes().size());
    }
}
