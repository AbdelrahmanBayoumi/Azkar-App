package com.bayoumi.services;

import com.bayoumi.models.settings.Language;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class TimedAzkarDownloadTest {

    private static final String VALID_JSON = "[{\"order\":1,\"content\":\"test\",\"count\":1,\"type\":0}]";

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void downloadAndReplaceFilesAtomically_replacesExistingOnAllSuccess() throws Exception {
        Path dir = tempFolder.newFolder("azkar").toPath();
        for (Language lang : Language.values()) {
            Files.write(dir.resolve(lang.getLocale() + ".json"), "old".getBytes(StandardCharsets.UTF_8));
        }

        TimedAzkarService.downloadAndReplaceFilesAtomically("v1.0.3", dir,
                (url, target) -> Files.write(target, VALID_JSON.getBytes(StandardCharsets.UTF_8)));

        for (Language lang : Language.values()) {
            String content = new String(Files.readAllBytes(dir.resolve(lang.getLocale() + ".json")), StandardCharsets.UTF_8);
            assertEquals(VALID_JSON, content);
            assertFalse(Files.exists(dir.resolve(lang.getLocale() + ".json.tmp")));
        }
    }

    @Test
    public void downloadAndReplaceFilesAtomically_preservesExistingWhenSecondDownloadFails() throws Exception {
        Path dir = tempFolder.newFolder("azkar-fail").toPath();
        for (Language lang : Language.values()) {
            Files.write(dir.resolve(lang.getLocale() + ".json"), ("old-" + lang.getLocale()).getBytes(StandardCharsets.UTF_8));
        }

        AtomicInteger count = new AtomicInteger();
        try {
            TimedAzkarService.downloadAndReplaceFilesAtomically("v1.0.3", dir, (url, target) -> {
                if (count.incrementAndGet() == 2) {
                    throw new IOException("network drop");
                }
                Files.write(target, VALID_JSON.getBytes(StandardCharsets.UTF_8));
            });
            fail("Expected IOException");
        } catch (IOException expected) {
            // expected
        }

        for (Language lang : Language.values()) {
            String content = new String(Files.readAllBytes(dir.resolve(lang.getLocale() + ".json")), StandardCharsets.UTF_8);
            assertEquals("old-" + lang.getLocale(), content);
            assertFalse(Files.exists(dir.resolve(lang.getLocale() + ".json.tmp")));
        }
    }

    @Test
    public void downloadAndReplaceFilesAtomically_preservesExistingOnEmptyJsonArray() throws Exception {
        Path dir = tempFolder.newFolder("azkar-empty").toPath();
        for (Language lang : Language.values()) {
            Files.write(dir.resolve(lang.getLocale() + ".json"), "existing".getBytes(StandardCharsets.UTF_8));
        }

        try {
            TimedAzkarService.downloadAndReplaceFilesAtomically("v1.0.3", dir,
                    (url, target) -> Files.write(target, "[]".getBytes(StandardCharsets.UTF_8)));
            fail("Expected IOException");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("empty"));
        }

        for (Language lang : Language.values()) {
            String content = new String(Files.readAllBytes(dir.resolve(lang.getLocale() + ".json")), StandardCharsets.UTF_8);
            assertEquals("existing", content);
            assertFalse(Files.exists(dir.resolve(lang.getLocale() + ".json.tmp")));
        }
    }
}
