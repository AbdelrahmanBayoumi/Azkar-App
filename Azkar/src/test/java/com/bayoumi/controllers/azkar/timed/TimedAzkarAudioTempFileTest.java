package com.bayoumi.controllers.azkar.timed;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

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
}
