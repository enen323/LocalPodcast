package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.HttpDataSource;

import com.localpodcast.core.model.PlaybackError;

import org.junit.Test;

/**
 * 媒体错误映射单测：404、超时、解码失败与网络错误。
 */
public class PlaybackErrorMapperTest {

    @Test
    public void notFoundIsMappedToReadableReason() {
        HttpDataSource.InvalidResponseCodeException cause =
                new HttpDataSource.InvalidResponseCodeException(404, "Not Found", null, null, null, null);

        PlaybackError error = PlaybackErrorMapper.map(
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, cause);

        assertEquals(PlaybackError.Kind.NOT_FOUND, error.getKind());
        assertTrue(error.isRetryable());
        assertTrue(error.getMessage().contains("404"));
    }

    @Test
    public void serverErrorIsMappedToNetworkKind() {
        HttpDataSource.InvalidResponseCodeException cause =
                new HttpDataSource.InvalidResponseCodeException(500, "Server Error", null, null, null, null);

        PlaybackError error = PlaybackErrorMapper.map(
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, cause);

        assertEquals(PlaybackError.Kind.NETWORK, error.getKind());
        assertTrue(error.getMessage().contains("500"));
    }

    @Test
    public void timeoutIsMappedToTimeoutKind() {
        PlaybackError error = PlaybackErrorMapper.map(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null);

        assertEquals(PlaybackError.Kind.TIMEOUT, error.getKind());
        assertTrue(error.isRetryable());
    }

    @Test
    public void decodingFailureIsMappedToDecodeKind() {
        PlaybackError error = PlaybackErrorMapper.map(
                PlaybackException.ERROR_CODE_DECODING_FAILED, null);

        assertEquals(PlaybackError.Kind.DECODE, error.getKind());
        assertTrue(error.isRetryable());
    }

    @Test
    public void unsupportedFormatIsMappedToDecodeKindWithoutRetry() {
        PlaybackError error = PlaybackErrorMapper.map(
                PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE, null);

        assertEquals(PlaybackError.Kind.DECODE, error.getKind());
        assertFalse(error.isRetryable());
    }

    @Test
    public void missingLocalFileIsNotRetryable() {
        PlaybackError error = PlaybackErrorMapper.map(
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, null);

        assertEquals(PlaybackError.Kind.NOT_FOUND, error.getKind());
        assertFalse(error.isRetryable());
    }

    @Test
    public void unknownErrorKeepsTheOriginalMessage() {
        PlaybackError error = PlaybackErrorMapper.map(PlaybackException.ERROR_CODE_UNSPECIFIED,
                new IllegalStateException("磁盘已满"));

        assertEquals(PlaybackError.Kind.UNKNOWN, error.getKind());
        assertEquals("磁盘已满", error.getMessage());
    }

    @Test
    public void nullExceptionProducesRetryableUnknownError() {
        PlaybackError error = PlaybackErrorMapper.map((PlaybackException) null);

        assertEquals(PlaybackError.Kind.UNKNOWN, error.getKind());
        assertTrue(error.isRetryable());
        assertFalse(error.getMessage().isEmpty());
    }
}
