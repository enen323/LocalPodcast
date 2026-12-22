package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.MediaKind;
import com.localpodcast.core.model.MediaSourceType;

import org.junit.Test;

/**
 * 播放源选择单测：本地优先、HLS 识别、视频降级与备用源规则。
 */
public class MediaSourceResolverTest {

    @Test
    public void downloadedLocalFileTakesPriorityOverStream() throws Exception {
        java.io.File local = java.io.File.createTempFile("local", ".mp3");
        local.deleteOnExit();
        String path = local.getAbsolutePath();
        Episode episode = audioEpisode("https://example.com/a.mp3", "audio/mpeg");

        MediaSourceType type = MediaSourceResolver.resolve(episode, path);

        assertEquals(MediaSourceType.LOCAL_FILE, type);
        assertEquals(path, MediaSourceResolver.resolveUri(episode, type, path));
    }

    @Test
    public void missingLocalFileFallsBackToTheOnlineStream() {
        Episode episode = audioEpisode("https://example.com/a.mp3", "audio/mpeg");

        MediaSourceType type = MediaSourceResolver.resolve(episode,
                "/data/podcasts/deleted-episode.mp3");

        assertEquals(MediaSourceType.STREAM, type);
        assertEquals("https://example.com/a.mp3",
                MediaSourceResolver.resolveUri(episode, type, "/data/podcasts/deleted-episode.mp3"));
    }

    @Test
    public void streamIsUsedWhenNoLocalFileExists() {
        Episode episode = audioEpisode("https://example.com/a.mp3", "audio/mpeg");

        MediaSourceType type = MediaSourceResolver.resolve(episode, null);

        assertEquals(MediaSourceType.STREAM, type);
        assertEquals("https://example.com/a.mp3", MediaSourceResolver.resolveUri(episode, type, null));
    }

    @Test
    public void hlsMimeTypeSelectsHlsStream() {
        Episode episode = audioEpisode("https://example.com/stream", "application/x-mpegURL");

        MediaSourceType type = MediaSourceResolver.resolve(episode, null);

        assertEquals(MediaSourceType.HLS_STREAM, type);
        assertEquals("application/x-mpegURL", MediaSourceResolver.resolveMimeType(episode, type));
    }

    @Test
    public void m3u8SuffixSelectsHlsStream() {
        Episode episode = audioEpisode("https://example.com/live.m3u8", null);

        assertEquals(MediaSourceType.HLS_STREAM, MediaSourceResolver.resolve(episode, null));
    }

    @Test
    public void appleMpegUrlMimeTypeIsRecognised() {
        assertTrue(MediaSourceResolver.isHls("https://example.com/live",
                "application/vnd.apple.mpegurl"));
    }

    @Test
    public void videoEpisodeIsNotPlayable() {
        Episode episode = new Episode();
        episode.mediaKind = MediaKind.VIDEO;
        episode.enclosureUrl = "https://example.com/v.mp4";
        episode.mimeType = "video/mp4";

        MediaSourceType type = MediaSourceResolver.resolve(episode, null);

        assertEquals(MediaSourceType.VIDEO_UNSUPPORTED, type);
        assertFalse(type.isPlayable());
    }

    @Test
    public void videoMimeTypeOnAudioEpisodeIsAlsoUnsupported() {
        Episode episode = audioEpisode("https://example.com/v.mp4", "video/mp4");

        assertEquals(MediaSourceType.VIDEO_UNSUPPORTED, MediaSourceResolver.resolve(episode, null));
    }

    @Test
    public void audioEnclosureIsPreferredOverHlsAlternateStream() {
        Episode episode = audioEpisode("https://example.com/a.mp3", "audio/mpeg");
        episode.alternateUrl = "https://example.com/video.m3u8";
        episode.alternateMimeType = "application/x-mpegURL";

        MediaSourceType type = MediaSourceResolver.resolve(episode, null);

        assertEquals(MediaSourceType.STREAM, type);
        assertEquals("https://example.com/a.mp3", MediaSourceResolver.resolveUri(episode, type, null));
    }

    @Test
    public void videoAlternateStreamIsNotUsedAsPlaybackSource() {
        Episode episode = new Episode();
        episode.enclosureUrl = null;
        episode.alternateUrl = "https://example.com/video.m3u8";
        episode.alternateMimeType = "video/mp4";

        assertEquals(MediaSourceType.UNPLAYABLE, MediaSourceResolver.resolve(episode, null));
        assertNull(MediaSourceResolver.resolveUri(episode, MediaSourceType.UNPLAYABLE, null));
    }

    @Test
    public void episodeWithoutMediaAddressIsUnplayable() {
        Episode episode = new Episode();

        assertEquals(MediaSourceType.UNPLAYABLE, MediaSourceResolver.resolve(episode, null));
    }

    @Test
    public void localMimeTypeIsGuessedFromFileSuffix() {
        assertEquals("audio/mpeg", MediaSourceResolver.guessLocalMimeType("/tmp/a.mp3"));
        assertEquals("audio/mp4", MediaSourceResolver.guessLocalMimeType("/tmp/a.m4a"));
        assertEquals("audio/opus", MediaSourceResolver.guessLocalMimeType("/tmp/a.opus"));
        assertEquals("application/x-mpegURL", MediaSourceResolver.guessLocalMimeType("/tmp/a.m3u8"));
        assertNull(MediaSourceResolver.guessLocalMimeType("/tmp/a.bin"));
    }

    @Test
    public void queryStringDoesNotBreakHlsDetection() {
        assertTrue(MediaSourceResolver.isHls("https://example.com/live.m3u8?token=abc", null));
    }

    private static Episode audioEpisode(String url, String mimeType) {
        Episode episode = new Episode();
        episode.enclosureUrl = url;
        episode.mimeType = mimeType;
        episode.mediaKind = MediaKind.AUDIO;
        return episode;
    }
}
