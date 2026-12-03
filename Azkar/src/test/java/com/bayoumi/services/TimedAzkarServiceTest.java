package com.bayoumi.services;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class TimedAzkarServiceTest {

    private static final List<String> LOCALES = Arrays.asList("ar", "en");

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void downloadAndReplaceReleaseFiles_replacesAllFilesAfterSuccessfulDownloads() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[\"old-ar\"]");
        write(targetDir.resolve("en.json"), "[\"old-en\"]");
        List<String> requestedUrls = new ArrayList<>();

        TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
            requestedUrls.add(url);
            write(destination, "[\"new-" + destination.getFileName() + "\"]");
        });

        Assert.assertEquals(Arrays.asList(
                "https://github.com/Seen-Arabic/Morning-And-Evening-Adhkar-DB/releases/download/1.3.0/ar.json",
                "https://github.com/Seen-Arabic/Morning-And-Evening-Adhkar-DB/releases/download/1.3.0/en.json"), requestedUrls);
        Assert.assertEquals("[\"new-ar.json\"]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[\"new-en.json\"]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenDownloadFails() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[\"old-ar\"]");
        write(targetDir.resolve("en.json"), "[\"old-en\"]");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
                if (destination.getFileName().toString().startsWith("ar")) {
                    write(destination, "[\"new-ar\"]");
                    return;
                }
                throw new IOException("simulated download failure");
            });
            Assert.fail("A failed download must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("[\"old-ar\"]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[\"old-en\"]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenPayloadIsNotJsonArray() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[\"old-ar\"]");
        write(targetDir.resolve("en.json"), "[\"old-en\"]");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
                if (destination.getFileName().toString().startsWith("ar")) {
                    write(destination, "<html>rate limited</html>");
                    return;
                }
                write(destination, "[\"new-en\"]");
            });
            Assert.fail("An invalid downloaded payload must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("[\"old-ar\"]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[\"old-en\"]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    private static void write(Path file, String content) throws IOException {
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static long countStagingDirectories(Path dir) throws IOException {
        try (Stream<Path> paths = Files.list(dir)) {
            return paths
                    .filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith(".azkar-download-"))
                    .collect(Collectors.toList())
                    .size();
        }
    }
}
