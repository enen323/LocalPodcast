package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

/**
 * 断点续传下载器单测（DL-03）：206 续写、200 忽略 Range、校验器变化、
 * 大小校验、原子重命名、416 分支与错误分类。
 */
public class EpisodeDownloaderTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private MockWebServer server;
    private OkHttpClient client;
    private EpisodeDownloader downloader;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        client = new OkHttpClient.Builder()
                .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .callTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .build();
        downloader = new EpisodeDownloader(client);
    }

    @After
    public void tearDown() throws IOException {
        client.dispatcher().executorService().shutdown();
        server.shutdown();
    }

    @Test
    public void downloadsWholeFileAndRenamesAtomically() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        File target = new File(folder.getRoot(), "1.mp3");
        DownloadOutcome outcome = download(server, part, target, null, null, 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        assertTrue(target.exists());
        assertFalse(part.exists());
        assertEquals("abcdefghij", read(target));
        assertEquals(10L, outcome.getBytesDownloaded());
    }

    @Test
    public void resumesFromExistingPartWithRangeRequest() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 4-9/10")
                .setBody("efghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        write(part, "abcd");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, null, null, 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        RecordedRequest request = server.takeRequest();
        assertEquals("bytes=4-", request.getHeader("Range"));
        assertEquals("abcdefghij", read(target));
    }

    @Test
    public void serverIgnoringRangeRestartsFromScratchWithoutCorruption() throws Exception {
        // 服务器忽略 Range，直接返回完整内容。
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        write(part, "abcd");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, null, null, 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        // 旧分片被丢弃，文件从头写入，没有被污染。
        assertEquals("abcdefghij", read(target));
        RecordedRequest request = server.takeRequest();
        assertEquals("bytes=4-", request.getHeader("Range"));
    }

    @Test
    public void changedEtagDiscardsOldPartAndDownloadsAgain() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 4-9/10")
                .setHeader("ETag", "\"etag-2\"")
                .setBody("efghij"));
        server.enqueue(new MockResponse().setResponseCode(200)
                .setHeader("ETag", "\"etag-2\"")
                .setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        write(part, "abcd");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, "\"etag-1\"", null, 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        assertEquals("abcdefghij", read(target));
        RecordedRequest first = server.takeRequest();
        assertEquals("bytes=4-", first.getHeader("Range"));
        RecordedRequest second = server.takeRequest();
        assertEquals(null, second.getHeader("Range"));
    }

    @Test
    public void changedLastModifiedAlsoInvalidatesPart() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 4-9/10")
                .setHeader("Last-Modified", "Tue, 03 Jun 2025 11:05:30 GMT")
                .setBody("efghij"));
        server.enqueue(new MockResponse().setResponseCode(200)
                .setHeader("Last-Modified", "Tue, 03 Jun 2025 11:05:30 GMT")
                .setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        write(part, "abcd");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, null,
                "Tue, 03 Jun 2024 11:05:30 GMT", 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        assertEquals("abcdefghij", read(target));
    }

    @Test
    public void sizeMismatchIsReportedAsRetryable() throws Exception {
        // 服务器声明总长 20 字节，实际只返回 10 字节。
        server.enqueue(new MockResponse().setResponseCode(206)
                .setHeader("Content-Range", "bytes 0-9/20")
                .setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, null, null, 20L);

        assertEquals(DownloadOutcome.Type.RETRYABLE_ERROR, outcome.getType());
        assertNotNull(outcome.getMessage());
        assertFalse(target.exists());
    }

    @Test
    public void rangeNotSatisfiableWithCompleteFileIsTreatedAsCompleted() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(416));

        File part = new File(folder.getRoot(), "1.mp3.part");
        write(part, "abcdefghij");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, null, null, 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        assertEquals("abcdefghij", read(target));
    }

    @Test
    public void rangeNotSatisfiableRestartsFromScratch() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(416));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        write(part, "ab");
        File target = new File(folder.getRoot(), "1.mp3");

        DownloadOutcome outcome = download(server, part, target, null, null, 10L);

        assertEquals(DownloadOutcome.Type.COMPLETED, outcome.getType());
        assertEquals("abcdefghij", read(target));
    }

    @Test
    public void notFoundIsPermanentError() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(404));

        DownloadOutcome outcome = download(server, new File(folder.getRoot(), "1.mp3.part"),
                new File(folder.getRoot(), "1.mp3"), null, null, 0L);

        assertEquals(DownloadOutcome.Type.PERMANENT_ERROR, outcome.getType());
        assertTrue(outcome.getMessage().contains("404"));
    }

    @Test
    public void forbiddenAndGoneArePermanentErrors() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(403));
        DownloadOutcome forbidden = download(server, new File(folder.getRoot(), "a.mp3.part"),
                new File(folder.getRoot(), "a.mp3"), null, null, 0L);
        assertEquals(DownloadOutcome.Type.PERMANENT_ERROR, forbidden.getType());

        server.enqueue(new MockResponse().setResponseCode(410));
        DownloadOutcome gone = download(server, new File(folder.getRoot(), "b.mp3.part"),
                new File(folder.getRoot(), "b.mp3"), null, null, 0L);
        assertEquals(DownloadOutcome.Type.PERMANENT_ERROR, gone.getType());
    }

    @Test
    public void serverErrorAndRateLimitAreRetryable() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(500));
        DownloadOutcome serverError = download(server, new File(folder.getRoot(), "a.mp3.part"),
                new File(folder.getRoot(), "a.mp3"), null, null, 0L);
        assertEquals(DownloadOutcome.Type.RETRYABLE_ERROR, serverError.getType());

        server.enqueue(new MockResponse().setResponseCode(429));
        DownloadOutcome rateLimited = download(server, new File(folder.getRoot(), "b.mp3.part"),
                new File(folder.getRoot(), "b.mp3"), null, null, 0L);
        assertEquals(DownloadOutcome.Type.RETRYABLE_ERROR, rateLimited.getType());
    }

    @Test
    public void disconnectedServerIsRetryable() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("abcdefghij")
                .setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY));

        DownloadOutcome outcome = download(server, new File(folder.getRoot(), "1.mp3.part"),
                new File(folder.getRoot(), "1.mp3"), null, null, 0L);

        assertEquals(DownloadOutcome.Type.RETRYABLE_ERROR, outcome.getType());
    }

    @Test
    public void cancellationStopsWritingAndKeepsDownloadedBytes() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));

        File part = new File(folder.getRoot(), "1.mp3.part");
        File target = new File(folder.getRoot(), "1.mp3");
        DownloadOutcome outcome = downloader.download(server.url("/a.mp3").toString(), part, target,
                null, null, 10L, null, () -> true);

        assertEquals(DownloadOutcome.Type.CANCELLED, outcome.getType());
        assertFalse(target.exists());
    }

    @Test
    public void progressIsReportedWhileDownloading() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("abcdefghij"));

        final long[] reported = new long[2];
        File part = new File(folder.getRoot(), "1.mp3.part");
        File target = new File(folder.getRoot(), "1.mp3");
        downloader.download(server.url("/a.mp3").toString(), part, target, null, null, 10L,
                (bytes, total, etag, lastModified) -> {
                    reported[0] = bytes;
                    reported[1] = total;
                }, null);

        assertEquals(10L, reported[0]);
        assertEquals(10L, reported[1]);
    }

    @Test
    public void contentRangeParsingKeepsTotalLength() {
        assertEquals(1000L, EpisodeDownloader.totalFromContentRange("bytes 100-999/1000"));
        assertEquals(-1L, EpisodeDownloader.totalFromContentRange("bytes 100-999/*"));
        assertEquals(-1L, EpisodeDownloader.totalFromContentRange(null));
        assertEquals(100L, EpisodeDownloader.startFromContentRange("bytes 100-999/1000"));
    }

    @Test
    public void validatorChangeIsDetected() {
        assertTrue(EpisodeDownloader.validatorChanged("\"a\"", null, "\"b\"", null));
        assertFalse(EpisodeDownloader.validatorChanged("\"a\"", null, "\"a\"", null));
        assertTrue(EpisodeDownloader.validatorChanged(null, "x", null, "y"));
        assertFalse(EpisodeDownloader.validatorChanged(null, null, "\"a\"", "x"));
    }

    private DownloadOutcome download(MockWebServer server, File part, File target, String etag,
                                    String lastModified, long expected) {
        return downloader.download(server.url("/media.mp3").toString(), part, target, etag,
                lastModified, expected, null, null);
    }

    private static void write(File file, String content) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            raf.setLength(0L);
            raf.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String read(File file) throws IOException {
        byte[] bytes = new byte[(int) file.length()];
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            raf.readFully(bytes);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
