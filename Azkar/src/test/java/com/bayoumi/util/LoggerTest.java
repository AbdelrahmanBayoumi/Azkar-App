package com.bayoumi.util;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

public class LoggerTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void writesAndFlushesLogsToRotatingFileOnShutdown() throws Exception {
        Path logDir = tempFolder.newFolder("logs").toPath();
        Logger.init(logDir);

        Logger.info("first-message");
        Logger.warn("second-message");
        Logger.shutdown();

        Path logFile = logDir.resolve("debug.0.log");
        assertTrue("Expected JUL log file to exist", Files.exists(logFile));
        String content = new String(Files.readAllBytes(logFile), StandardCharsets.UTF_8);
        assertTrue(content.contains("first-message"));
        assertTrue(content.contains("WARNING: second-message"));
    }
}
