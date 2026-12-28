package com.bayoumi.util.web;

import com.sun.net.httpserver.HttpServer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FileDownloaderTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private HttpServer startServer(int status, byte[] body) throws IOException {
        return startServer(status, body, null);
    }

    private HttpServer startServer(int status, byte[] body, AtomicInteger requestCount) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/file", exchange -> {
            if (requestCount != null) {
                requestCount.incrementAndGet();
            }
            exchange.sendResponseHeaders(status, body.length);
            if (body.length > 0) {
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
            }
            exchange.close();
        });
        server.start();
        return server;
    }

    @Test
    public void downloadFile_returnsFalseForInvalidInputs() {
        File dest = new File(tempFolder.getRoot(), "audio.mp3");
        assertFalse(FileDownloader.downloadFile(null, dest));
        assertFalse(FileDownloader.downloadFile("", dest));
        assertFalse(FileDownloader.downloadFile("https://example.com/audio.mp3", null));
    }

    @Test
    public void ensureParentDirectory_createsMissingNestedDirectoriesAndFailsOnFileParent() throws IOException {
        File nested = new File(tempFolder.getRoot(), "a/b/c/audio.mp3");
        assertFalse(nested.getParentFile().exists());
        assertTrue(FileDownloader.ensureParentDirectory(nested));
        assertTrue(nested.getParentFile().isDirectory());

        File fileAsParent = tempFolder.newFile("not-a-dir");
        File blocked = new File(fileAsParent, "audio.mp3");
        assertFalse(FileDownloader.ensureParentDirectory(blocked));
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

    @Test
    public void downloadFile_createsParentDirsAndOverwritesExistingFileOn200() throws IOException {
        byte[] firstPayload = "first-audio".getBytes(StandardCharsets.UTF_8);
        byte[] secondPayload = "second-audio-updated".getBytes(StandardCharsets.UTF_8);
        HttpServer firstServer = startServer(200, firstPayload);
        HttpServer secondServer = startServer(200, secondPayload);
        try {
            File dest = new File(tempFolder.getRoot(), "missing/dir/audio.mp3");
            assertFalse(dest.getParentFile().exists());

            String firstUrl = "http://127.0.0.1:" + firstServer.getAddress().getPort() + "/file";
            assertTrue(FileDownloader.downloadFile(firstUrl, dest));
            assertEquals("first-audio", new String(Files.readAllBytes(dest.toPath()), StandardCharsets.UTF_8));

            String secondUrl = "http://127.0.0.1:" + secondServer.getAddress().getPort() + "/file";
            assertTrue(FileDownloader.downloadFile(secondUrl, dest));
            assertEquals("second-audio-updated", new String(Files.readAllBytes(dest.toPath()), StandardCharsets.UTF_8));
        } finally {
            firstServer.stop(0);
            secondServer.stop(0);
        }
    }

    @Test
    public void downloadFile_deletesDestinationOnNon200AndEmptyBody() throws IOException {
        HttpServer notFoundServer = startServer(404, "not found".getBytes(StandardCharsets.UTF_8));
        HttpServer emptyServer = startServer(200, new byte[0]);
        try {
            File dest404 = new File(tempFolder.getRoot(), "bad404.mp3");
            String url404 = "http://127.0.0.1:" + notFoundServer.getAddress().getPort() + "/file";
            assertFalse(FileDownloader.downloadFile(url404, dest404));
            assertFalse(dest404.exists());

            File destEmpty = new File(tempFolder.getRoot(), "empty200.mp3");
            String urlEmpty = "http://127.0.0.1:" + emptyServer.getAddress().getPort() + "/file";
            assertFalse(FileDownloader.downloadFile(urlEmpty, destEmpty));
            assertFalse(destEmpty.exists());
        } finally {
            notFoundServer.stop(0);
            emptyServer.stop(0);
        }
    }

    @Test
    public void downloadFile_returnsFalseWhenParentIsFile() throws IOException {
        AtomicInteger requestCount = new AtomicInteger();
        HttpServer server = startServer(200, "audio-bytes".getBytes(StandardCharsets.UTF_8), requestCount);
        try {
            File fileAsParent = tempFolder.newFile("parent-file");
            File blocked = new File(fileAsParent, "audio.mp3");
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/file";
            assertFalse(FileDownloader.downloadFile(url, blocked));
            assertEquals(0, requestCount.get());
        } finally {
            server.stop(0);
        }
    }
}
