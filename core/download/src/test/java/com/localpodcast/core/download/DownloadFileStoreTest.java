package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

/**
 * 下载文件存储单测（DL-07）：存放目录、文件命名与扩展名推导。
 */
public class DownloadFileStoreTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void filesAreStoredInTheGivenDirectoryWithEpisodeIdPrefix() throws IOException {
        DownloadFileStore store = new DownloadFileStore(folder.newFolder("podcasts"));

        File file = store.finalFile(42L, "audio/mpeg", "https://example.com/a.mp3");

        assertTrue(file.getAbsolutePath().startsWith(store.getRootDirectory().getAbsolutePath()));
        assertEquals("42.mp3", file.getName());
    }

    @Test
    public void partFileIsFinalFilePlusSuffix() throws IOException {
        DownloadFileStore store = new DownloadFileStore(folder.newFolder("podcasts"));

        File finalFile = store.finalFile(7L, "audio/mpeg", null);
        File partFile = store.partFile(finalFile);

        assertEquals(finalFile.getName() + ".part", partFile.getName());
        assertEquals(finalFile.getParent(), partFile.getParent());
    }

    @Test
    public void extensionIsDerivedFromMimeType() {
        assertEquals("mp3", DownloadFileStore.extensionFor("audio/mpeg", null));
        assertEquals("m4a", DownloadFileStore.extensionFor("audio/mp4", null));
        assertEquals("m4a", DownloadFileStore.extensionFor("audio/x-m4a", null));
        assertEquals("ogg", DownloadFileStore.extensionFor("audio/ogg", null));
        assertEquals("opus", DownloadFileStore.extensionFor("audio/opus", null));
        assertEquals("aac", DownloadFileStore.extensionFor("audio/aac", null));
        assertEquals("wav", DownloadFileStore.extensionFor("audio/x-wav", null));
        assertEquals("flac", DownloadFileStore.extensionFor("audio/flac", null));
        assertEquals("mp3", DownloadFileStore.extensionFor("audio/mpeg; charset=utf-8", null));
    }

    @Test
    public void extensionFallsBackToUrlSuffix() {
        assertEquals("mp3", DownloadFileStore.extensionFor(null, "https://example.com/a.mp3"));
        assertEquals("m4a", DownloadFileStore.extensionFor(null,
                "https://example.com/a.m4a?token=1"));
        assertEquals("mp3", DownloadFileStore.extensionFor("", "https://example.com/a.mp3#frag"));
    }

    @Test
    public void illegalCharactersAreFilteredAndFallbackUsed() {
        assertEquals("mp3", DownloadFileStore.extensionFor(null, "https://example.com/a"));
        assertEquals("mp3", DownloadFileStore.extensionFor(null, "https://example.com/a.verylongext"));
        assertEquals("mp3", DownloadFileStore.extensionFor(null, "https://example.com/a.p%20d"));
        assertEquals("mp3", DownloadFileStore.extensionFor(null, null));
    }

    @Test
    public void fileNameNeverContainsEpisodeTitleOrPathCharacters() throws IOException {
        DownloadFileStore store = new DownloadFileStore(folder.newFolder("podcasts"));

        File file = store.finalFile(3L, "audio/mpeg", "https://example.com/../../etc/passwd");

        assertEquals("3.mp3", file.getName());
        assertEquals(store.getRootDirectory().getAbsolutePath(), file.getParent());
    }

    @Test
    public void existingFilesAreFoundByEpisodeId() throws IOException {
        DownloadFileStore store = new DownloadFileStore(folder.newFolder("podcasts"));
        File file = store.finalFile(11L, "audio/mpeg", null);
        assertTrue(file.createNewFile());

        assertNotNull(store.findFinalFile(11L));
        assertNull(store.findPartFile(11L));
        assertEquals(11L, DownloadFileStore.episodeIdOf(file));
    }

    @Test
    public void nonNumericFileNamesHaveNoEpisodeId() {
        assertEquals(-1L, DownloadFileStore.episodeIdOf(new File("/tmp/unknown.mp3")));
    }

    @Test
    public void listFilesReturnsDirectoryContent() throws IOException {
        DownloadFileStore store = new DownloadFileStore(folder.newFolder("podcasts"));
        store.finalFile(1L, "audio/mpeg", null).createNewFile();
        store.finalFile(2L, "audio/mpeg", null).createNewFile();

        assertEquals(2, store.listFiles().length);
        assertEquals(2, store.listFilePaths().size());
    }
}
