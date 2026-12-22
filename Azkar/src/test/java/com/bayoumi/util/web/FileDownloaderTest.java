package com.bayoumi.util.web;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FileDownloaderTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void downloadFile_returnsFalseForInvalidInputs() {
        File dest = new File(tempFolder.getRoot(), "audio.mp3");
        assertFalse(FileDownloader.downloadFile(null, dest));
        assertFalse(FileDownloader.downloadFile("", dest));
        assertFalse(FileDownloader.downloadFile("https://example.com/audio.mp3", null));
    }

    @Test
    public void ensureParentDirectory_createsMissingNestedDirectories() {
        File nested = new File(tempFolder.getRoot(), "a/b/c/audio.mp3");
        assertFalse(nested.getParentFile().exists());
        assertTrue(FileDownloader.ensureParentDirectory(nested));
        assertTrue(nested.getParentFile().isDirectory());
    }

    @Test
    public void isDownloadedFileValid_checksStatusAndNonEmptyFile() throws IOException {
        File emptyFile = tempFolder.newFile("empty.mp3");
        assertFalse(FileDownloader.isDownloadedFileValid(200, emptyFile));

        File nonEmpty = tempFolder.newFile("sound.mp3");
        Files.write(nonEmpty.toPath(), "data".getBytes(StandardCharsets.UTF_8));
        assertTrue(FileDownloader.isDownloadedFileValid(200, nonEmpty));
        assertFalse(FileDownloader.isDownloadedFileValid(404, nonEmpty));
        assertFalse(FileDownloader.isDownloadedFileValid(200, null));
    }
}
