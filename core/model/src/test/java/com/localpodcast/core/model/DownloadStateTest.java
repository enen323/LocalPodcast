package com.localpodcast.core.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DownloadStateTest {

    @Test
    public void terminalStatesMatchPlan() {
        assertEquals(5, DownloadState.values().length);
        assertEquals(DownloadState.QUEUED, DownloadState.valueOf("QUEUED"));
        assertEquals(DownloadState.COMPLETED, DownloadState.valueOf("COMPLETED"));
    }

    @Test
    public void mediaKindHasAudioAndVideo() {
        assertEquals(MediaKind.AUDIO, MediaKind.valueOf("AUDIO"));
        assertEquals(MediaKind.VIDEO, MediaKind.valueOf("VIDEO"));
    }
}
