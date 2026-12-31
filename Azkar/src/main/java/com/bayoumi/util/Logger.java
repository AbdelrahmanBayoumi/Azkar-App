package com.bayoumi.util;

import io.sentry.Sentry;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;

/**
 * Facade for application logging backed by a bounded async writer and rotating JUL {@link FileHandler}.
 */
public class Logger {

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("'['dd-MM-yyyy'] ['hh:mm:ss.SSS a']'");
    private static final int MAX_LOG_BYTES = 2 * 1024 * 1024; // 2 MB per file
    private static final int MAX_LOG_FILES = 3;
    private static final int QUEUE_CAPACITY = 512;
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 2L;

    private static final Object FILE_LOCK = new Object();
    private static FileHandler fileHandler;
    private static volatile ExecutorService logExecutor = createExecutor();

    private Logger() {
    }

    private static ExecutorService createExecutor() {
        return new ThreadPoolExecutor(
                1, 1,
                0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(QUEUE_CAPACITY),
                runnable -> {
                    Thread t = new Thread(runnable, "Azkar-Logger");
                    t.setDaemon(true);
                    return t;
                },
                (rejected, executor) -> {
                    if (executor.isShutdown()) {
                        rejected.run();
                    } else {
                        System.err.println(now() + " => WARNING: Log queue full; dropped log task.");
                    }
                }
        );
    }

    public static synchronized void init() {
        init(Paths.get(Constants.assetsPath, "logs"));
    }

    static synchronized void init(Path logDir) {
        try {
            Files.createDirectories(logDir);
            closeFileHandlerLocked();
            if (logExecutor == null || logExecutor.isShutdown()) {
                logExecutor = createExecutor();
            }
            // Escape '%' so JUL FileHandler does not interpret directory characters as placeholders.
            String escapedDir = logDir.toAbsolutePath().toString().replace("%", "%%");
            String pattern = escapedDir + File.separator + "debug.%g.log";
            FileHandler handler = new FileHandler(pattern, MAX_LOG_BYTES, MAX_LOG_FILES, true);
            handler.setEncoding("UTF-8");
            handler.setFormatter(new Formatter() {
                @Override
                public String format(LogRecord record) {
                    return record.getMessage() + System.lineSeparator();
                }
            });
            synchronized (FILE_LOCK) {
                fileHandler = handler;
            }
        } catch (IOException ex) {
            System.err.println(ex.getLocalizedMessage());
        }
    }

    public static void info(String msg) {
        submitAsync(() -> writeLine(now() + " => " + msg, false));
    }

    public static void infoSync(String msg) {
        writeLine(now() + " => " + msg, false);
    }

    public static void debug(Object msg) {
        if (Constants.RUNNING_MODE.equals(Constants.Mode.DEVELOPMENT)) {
            System.out.println(now() + " => " + msg);
        }
    }

    public static void warn(String msg) {
        submitAsync(() -> writeLine(now() + " => WARNING: " + msg, false));
    }

    public static void warn(String msg, Throwable throwable) {
        submitAsync(() -> {
            String suffix = throwable != null ? " (" + throwable.getLocalizedMessage() + ")" : "";
            writeLine(now() + " => WARNING: " + msg + suffix, false);
        });
    }

    public static void error(String msg, Throwable throwable, String className) {
        submitAsync(() -> {
            if (throwable == null) {
                return;
            }
            if (Constants.RUNNING_MODE.equals(Constants.Mode.DEVELOPMENT)) {
                throwable.printStackTrace();
            } else {
                Sentry.captureException(throwable);
            }
            String formatted = now() + " => Exception[ " + throwable.getLocalizedMessage() + " ] in => " + className;
            if (msg != null) {
                formatted += " => " + msg;
            }
            writeLine(formatted, true);
        });
    }

    public static synchronized void shutdown() {
        ExecutorService executor = logExecutor;
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException ex) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        closeFileHandlerLocked();
    }

    private static void submitAsync(Runnable task) {
        ExecutorService executor = logExecutor;
        if (executor == null || executor.isShutdown()) {
            task.run();
            return;
        }
        executor.execute(task);
    }

    private static void writeLine(String line, boolean stderr) {
        if (stderr) {
            System.err.println(line);
        } else {
            System.out.println(line);
        }
        synchronized (FILE_LOCK) {
            if (fileHandler != null) {
                fileHandler.publish(new LogRecord(stderr ? Level.SEVERE : Level.INFO, line));
                fileHandler.flush();
            }
        }
    }

    private static void closeFileHandlerLocked() {
        synchronized (FILE_LOCK) {
            if (fileHandler != null) {
                fileHandler.flush();
                fileHandler.close();
                fileHandler = null;
            }
        }
    }

    private static String now() {
        return DATE_TIME_FORMAT.format(LocalDateTime.now());
    }
}
