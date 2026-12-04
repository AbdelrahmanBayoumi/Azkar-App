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
        write(targetDir.resolve("ar.json"), "[{\"content\":\"old-ar\"}]");
        write(targetDir.resolve("en.json"), "[{\"content\":\"old-en\"}]");
        List<String> requestedUrls = new ArrayList<>();

        TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
            requestedUrls.add(url);
            write(destination, "[{\"type\":0,\"content\":\"new-" + destination.getFileName() + "\",\"audio\":\"\",\"count\":1}]");
        });

        Assert.assertEquals(Arrays.asList(
                "https://github.com/Seen-Arabic/Morning-And-Evening-Adhkar-DB/releases/download/1.3.0/ar.json",
                "https://github.com/Seen-Arabic/Morning-And-Evening-Adhkar-DB/releases/download/1.3.0/en.json"), requestedUrls);
        Assert.assertEquals("[{\"type\":0,\"content\":\"new-ar.json\",\"audio\":\"\",\"count\":1}]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[{\"type\":0,\"content\":\"new-en.json\",\"audio\":\"\",\"count\":1}]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenDownloadFails() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[{\"content\":\"old-ar\"}]");
        write(targetDir.resolve("en.json"), "[{\"content\":\"old-en\"}]");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
                if (destination.getFileName().toString().startsWith("ar")) {
                    write(destination, "[{\"type\":0,\"content\":\"new-ar\",\"audio\":\"\",\"count\":1}]");
                    return;
                }
                throw new IOException("simulated download failure");
            });
            Assert.fail("A failed download must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("[{\"content\":\"old-ar\"}]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[{\"content\":\"old-en\"}]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenPayloadIsNotJsonArray() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[{\"content\":\"old-ar\"}]");
        write(targetDir.resolve("en.json"), "[{\"content\":\"old-en\"}]");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
                if (destination.getFileName().toString().startsWith("ar")) {
                    write(destination, "<html>rate limited</html>");
                    return;
                }
                write(destination, "[{\"type\":0,\"content\":\"new-en\",\"audio\":\"\",\"count\":1}]");
            });
            Assert.fail("An invalid downloaded payload must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("[{\"content\":\"old-ar\"}]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[{\"content\":\"old-en\"}]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenPayloadHasNullEntry() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[{\"content\":\"old-ar\"}]");
        write(targetDir.resolve("en.json"), "[{\"content\":\"old-en\"}]");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
                if (destination.getFileName().toString().startsWith("ar")) {
                    write(destination, "[null]");
                    return;
                }
                write(destination, "[{\"type\":0,\"content\":\"new-en\",\"audio\":\"\",\"count\":1}]");
            });
            Assert.fail("A null entry would crash the loader and must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("[{\"content\":\"old-ar\"}]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("[{\"content\":\"old-en\"}]", read(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_restoresFirstFileWhenSecondMoveFails() throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[{\"content\":\"old-ar\"}]");
        Files.createDirectory(targetDir.resolve("en.json"));
        write(targetDir.resolve("en.json").resolve("keep"), "blocking directory");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES, (url, destination) -> {
                write(destination, "[{\"type\":0,\"content\":\"new-" + destination.getFileName() + "\",\"audio\":\"\",\"count\":1}]");
            });
            Assert.fail("A failure after the first move must abort and roll back the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("the already-replaced file must be restored", "[{\"content\":\"old-ar\"}]", read(targetDir.resolve("ar.json")));
        Assert.assertTrue("the blocking path must be left untouched", Files.isDirectory(targetDir.resolve("en.json")));
        Assert.assertEquals("temporary staging directories must be cleaned", 0, countStagingDirectories(targetDir));
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenAudioIsNull() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":0,\"content\":\"new\",\"audio\":null,\"count\":1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenContentIsBlank() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":0,\"content\":\" \",\"audio\":\"\",\"count\":1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenCountIsMissing() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":0,\"content\":\"new\",\"audio\":\"\"}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenCountIsNegative() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":0,\"content\":\"new\",\"audio\":\"\",\"count\":-1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenTypeIsMissing() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"content\":\"new\",\"audio\":\"\",\"count\":1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenTypeIsNull() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":null,\"content\":\"new\",\"audio\":\"\",\"count\":1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenTypeIsUnsupported() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":3,\"content\":\"new\",\"audio\":\"\",\"count\":1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenPayloadHasTrailingContent() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":0,\"content\":\"new\",\"audio\":\"\",\"count\":1}] trailing");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenPayloadHasDuplicateType() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":\"invalid\",\"type\":0,\"content\":\"new\",\"audio\":\"\",\"count\":1}]");
    }

    @Test
    public void downloadAndReplaceReleaseFiles_keepsOldFilesWhenPayloadCannotFillBothViews() throws Exception {
        assertInvalidPayloadKeepsOldFiles("[{\"type\":1,\"content\":\"new\",\"audio\":\"\",\"count\":1}]");
    }

    private void assertInvalidPayloadKeepsOldFiles(String payload) throws Exception {
        Path targetDir = tempFolder.newFolder("azkar").toPath();
        write(targetDir.resolve("ar.json"), "[{\"content\":\"old-ar\"}]");
        write(targetDir.resolve("en.json"), "[{\"content\":\"old-en\"}]");

        try {
            TimedAzkarService.downloadAndReplaceReleaseFiles("1.3.0", targetDir, LOCALES,
                    (url, destination) -> write(destination, payload));
            Assert.fail("An invalid downloaded payload must abort the update");
        } catch (IOException expected) {
            // Expected: the caller must see the failure.
        }

        Assert.assertEquals("old Arabic data must stay intact", "[{\"content\":\"old-ar\"}]", read(targetDir.resolve("ar.json")));
        Assert.assertEquals("old English data must stay intact", "[{\"content\":\"old-en\"}]", read(targetDir.resolve("en.json")));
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
