package com.bayoumi.util.concurrent;

import com.bayoumi.util.Logger;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared, lazily initialized daemon executors scoped by workload.
 */
public final class AppExecutors {
    private static final int IO_POOL_SIZE = 2;
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 2L;

    private static ExecutorService ioExecutor;
    private static ExecutorService dbWriterExecutor;
    private static ScheduledThreadPoolExecutor scheduler;
    private static boolean shuttingDown = false;

    private AppExecutors() {
    }

    static synchronized boolean isShuttingDown() {
        return shuttingDown;
    }

    public static synchronized boolean submitIo(Runnable task) {
        if (shuttingDown) {
            return false;
        }
        io().execute(wrapLogged(task, AppExecutors.class.getName() + ".submitIo()"));
        return true;
    }

    public static synchronized boolean submitDbWrite(Runnable task) {
        if (shuttingDown) {
            return false;
        }
        if (dbWriterExecutor == null) {
            dbWriterExecutor = Executors.newSingleThreadExecutor(daemonThreadFactory("Azkar-DBWriter-"));
        }
        dbWriterExecutor.execute(wrapLogged(task, AppExecutors.class.getName() + ".submitDbWrite()"));
        return true;
    }

    public static synchronized boolean schedule(Runnable task, long delay, TimeUnit unit) {
        if (shuttingDown) {
            return false;
        }
        scheduler().schedule(wrapLogged(task, AppExecutors.class.getName() + ".schedule()"), delay, unit);
        return true;
    }

    private static ExecutorService io() {
        if (ioExecutor == null && !shuttingDown) {
            ioExecutor = Executors.newFixedThreadPool(IO_POOL_SIZE, daemonThreadFactory("Azkar-IO-"));
        }
        return ioExecutor;
    }

    public static synchronized ScheduledExecutorService scheduler() {
        if (scheduler == null && !shuttingDown) {
            ScheduledThreadPoolExecutor executor =
                    new ScheduledThreadPoolExecutor(1, daemonThreadFactory("Azkar-Scheduler-"));
            executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
            executor.setRemoveOnCancelPolicy(true);
            scheduler = executor;
        }
        return scheduler;
    }

    public static void shutdown() {
        final ScheduledThreadPoolExecutor schedulerToStop;
        final ExecutorService ioToStop;
        final ExecutorService dbWriterToStop;
        synchronized (AppExecutors.class) {
            shuttingDown = true;
            schedulerToStop = scheduler;
            ioToStop = ioExecutor;
            dbWriterToStop = dbWriterExecutor;
        }
        shutdownExecutor(schedulerToStop);
        shutdownExecutor(ioToStop);
        shutdownExecutor(dbWriterToStop);
    }

    static synchronized void resetForTests() {
        shuttingDown = false;
        scheduler = null;
        ioExecutor = null;
        dbWriterExecutor = null;
    }

    private static Runnable wrapLogged(Runnable task, String context) {
        return () -> {
            try {
                task.run();
            } catch (Throwable ex) {
                Logger.error("Background task failed", ex, context);
            }
        };
    }

    private static void shutdownExecutor(ExecutorService executor) {
        if (executor == null || executor.isShutdown()) {
            return;
        }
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

    private static ThreadFactory daemonThreadFactory(String prefix) {
        final AtomicInteger counter = new AtomicInteger(1);
        return runnable -> {
            Thread thread = new Thread(runnable, prefix + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
    }
}
