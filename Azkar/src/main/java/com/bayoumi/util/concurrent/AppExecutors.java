package com.bayoumi.util.concurrent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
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
    private static ScheduledExecutorService scheduler;

    private AppExecutors() {
    }

    public static synchronized ExecutorService io() {
        if (ioExecutor == null || ioExecutor.isShutdown()) {
            ioExecutor = Executors.newFixedThreadPool(IO_POOL_SIZE, daemonThreadFactory("Azkar-IO-"));
        }
        return ioExecutor;
    }

    public static synchronized ScheduledExecutorService scheduler() {
        if (scheduler == null || scheduler.isShutdown()) {
            scheduler = Executors.newSingleThreadScheduledExecutor(daemonThreadFactory("Azkar-Scheduler-"));
        }
        return scheduler;
    }

    public static synchronized void shutdown() {
        shutdownExecutor(scheduler);
        shutdownExecutor(ioExecutor);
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
