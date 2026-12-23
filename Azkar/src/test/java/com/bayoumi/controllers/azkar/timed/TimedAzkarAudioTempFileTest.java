package com.bayoumi.controllers.azkar.timed;

import com.bayoumi.util.web.FileDownloader;
import com.sun.net.httpserver.HttpServer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class TimedAzkarAudioTempFileTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void createTempAudioFile_createsParentDirAndUniqueFiles() throws IOException {
        Path nestedDir = new File(tempFolder.getRoot(), "nested/audio").toPath();
        File first = TimedAzkarController.createTempAudioFile(nestedDir);
        File second = TimedAzkarController.createTempAudioFile(nestedDir);

        assertTrue(nestedDir.toFile().isDirectory());
        assertTrue(first.exists());
        assertTrue(second.exists());
        assertNotEquals(first.getAbsolutePath(), second.getAbsolutePath());
        assertTrue(first.getName().endsWith(".mp3"));
        assertTrue(second.getName().endsWith(".mp3"));
    }

    @Test
    public void deleteAudioFileQuietly_deletesExistingAndIgnoresNullOrMissing() throws IOException {
        File existing = tempFolder.newFile("temp-audio.mp3");
        assertTrue(existing.exists());
        TimedAzkarController.deleteAudioFileQuietly(existing);
        assertFalse(existing.exists());

        TimedAzkarController.deleteAudioFileQuietly(null);
        TimedAzkarController.deleteAudioFileQuietly(new File(tempFolder.getRoot(), "does-not-exist.mp3"));
    }

    @Test
    public void downloadFile_replacesPreCreatedTempAudioFile() throws IOException {
        byte[] payload = "mp3-bytes".getBytes(StandardCharsets.UTF_8);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/audio.mp3", exchange -> {
            exchange.sendResponseHeaders(200, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        });
        server.start();
        try {
            File target = TimedAzkarController.createTempAudioFile(new File(tempFolder.getRoot(), "dl").toPath());
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/audio.mp3";
            assertTrue(FileDownloader.downloadFile(url, target));
            assertArrayEquals(payload, Files.readAllBytes(target.toPath()));
        } finally {
            server.stop(0);
        }
    }
}
