package com.bayoumi.storage;

import com.bayoumi.models.azkar.SebhaItem;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class SebhaRepository {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private SebhaRepository() {
    }

    public static Path defaultStoragePath() {
        return Paths.get(Constants.assetsPath, "sebha.json");
    }

    public static List<SebhaItem> defaultItems() {
        return new ArrayList<>(Arrays.asList(
                new SebhaItem("default-1", "سبحان الله", 33, 0),
                new SebhaItem("default-2", "الحمد لله", 33, 0),
                new SebhaItem("default-3", "الله أكبر", 33, 0),
                new SebhaItem("default-4", "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير", 100, 0),
                new SebhaItem("default-5", "أستغفر الله العظيم", 100, 0)
        ));
    }

    /**
     * Cases: missing file, unreadable/corrupted JSON, empty array, valid JSON array.
     */
    public static List<SebhaItem> load(Path storagePath) {
        Objects.requireNonNull(storagePath, "storagePath must not be null");
        if (!Files.isRegularFile(storagePath)) {
            return defaultItems();
        }
        try {
            List<SebhaItem> loaded = OBJECT_MAPPER.readValue(
                    storagePath.toFile(),
                    new TypeReference<List<SebhaItem>>() {
                    }
            );
            if (loaded == null || loaded.isEmpty()) {
                return defaultItems();
            }
            List<SebhaItem> sanitized = new ArrayList<>();
            for (SebhaItem item : loaded) {
                if (item != null && item.getText() != null && !item.getText().trim().isEmpty()) {
                    sanitized.add(item);
                }
            }
            return sanitized.isEmpty() ? defaultItems() : sanitized;
        } catch (IOException ex) {
            Logger.error("Failed to read sebha.json; falling back to defaults.", ex,
                    SebhaRepository.class.getName() + ".load()");
            return defaultItems();
        }
    }

    public static void save(Path storagePath, List<SebhaItem> items) throws IOException {
        Objects.requireNonNull(storagePath, "storagePath must not be null");
        Objects.requireNonNull(items, "items must not be null");
        Path parent = storagePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tempDir = parent != null ? parent : Paths.get(".");
        Path tempFile = Files.createTempFile(tempDir, ".sebha-", ".tmp");
        try {
            OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValue(tempFile.toFile(), items);
            try {
                Files.move(tempFile, storagePath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tempFile, storagePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
}
