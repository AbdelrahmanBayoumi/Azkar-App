package com.bayoumi.storage;

import com.bayoumi.models.azkar.SebhaItem;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SebhaRepositoryTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void loadsDefaultsWhenStorageFileDoesNotExistOrIsCorrupted() throws Exception {
        Path missingPath = tempFolder.getRoot().toPath().resolve("missing-sebha.json");
        List<SebhaItem> defaults = SebhaRepository.load(missingPath);
        assertFalse(defaults.isEmpty());
        assertEquals(5, defaults.size());

        Path corruptedPath = tempFolder.newFile("corrupted.json").toPath();
        Files.write(corruptedPath, "{not-valid-json".getBytes(StandardCharsets.UTF_8));
        List<SebhaItem> recovered = SebhaRepository.load(corruptedPath);
        assertEquals(5, recovered.size());
    }

    @Test
    public void savesAndReloadsCustomItemsPreservingArabicAndCounts() throws Exception {
        Path storagePath = tempFolder.getRoot().toPath().resolve("nested/sebha.json");
        List<SebhaItem> custom = Arrays.asList(
                new SebhaItem("id-1", "سبحان الله وبحمده", 100, 42),
                new SebhaItem("id-2", "لا حول ولا قوة إلا بالله", 33, 33)
        );

        SebhaRepository.save(storagePath, custom);
        List<SebhaItem> reloaded = SebhaRepository.load(storagePath);

        assertEquals(2, reloaded.size());
        assertEquals("سبحان الله وبحمده", reloaded.get(0).getText());
        assertEquals(100, reloaded.get(0).getTargetCount());
        assertEquals(42, reloaded.get(0).getCurrentCount());
        assertTrue(reloaded.get(1).isCompleted());
    }

    @Test
    public void sebhaItemIncrementResetAndProgressWorkWithinBounds() {
        SebhaItem item = new SebhaItem("1", "سبحان الله", 2, 0);
        assertEquals(0.0, item.getProgress(), 0.001);
        assertFalse(item.isCompleted());

        item.increment();
        assertEquals(1, item.getCurrentCount());
        assertEquals(0.5, item.getProgress(), 0.001);

        item.increment();
        item.increment(); // capped at targetCount
        assertEquals(2, item.getCurrentCount());
        assertTrue(item.isCompleted());
        assertEquals(1.0, item.getProgress(), 0.001);

        item.reset();
        assertEquals(0, item.getCurrentCount());
        assertFalse(item.isCompleted());
    }

    @Test
    public void loadsItemsEvenWhenCurrentCountPrecedesTargetCountAndFiltersBlankEntries() throws Exception {
        Path jsonPath = tempFolder.newFile("out-of-order.json").toPath();
        String json = "[\n"
                + "  null,\n"
                + "  {\"id\":\"blank\",\"text\":\"   \",\"targetCount\":33,\"currentCount\":5},\n"
                + "  {\"id\":\"ordered\",\"currentCount\":42,\"targetCount\":100,\"text\":\"سبحان الله وبحمده\",\"completed\":false,\"extra\":\"ignored\"}\n"
                + "]";
        Files.write(jsonPath, json.getBytes(StandardCharsets.UTF_8));

        List<SebhaItem> loaded = SebhaRepository.load(jsonPath);
        assertEquals(1, loaded.size());
        assertEquals("سبحان الله وبحمده", loaded.get(0).getText());
        assertEquals(100, loaded.get(0).getTargetCount());
        assertEquals(42, loaded.get(0).getCurrentCount());
    }
}
