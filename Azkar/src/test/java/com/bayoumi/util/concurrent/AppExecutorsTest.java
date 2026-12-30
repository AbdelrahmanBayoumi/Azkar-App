package com.bayoumi.util.concurrent;

import org.junit.After;
import org.junit.Test;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AppExecutorsTest {

    @After
    public void tearDown() {
        AppExecutors.resetForTests();
    }

    @Test
    public void shutdownCancelsDelayedTasksImmediatelyAndDoesNotResurrectPools() {
        AtomicBoolean delayedTaskRan = new AtomicBoolean(false);
        AppExecutors.scheduler().schedule(() -> delayedTaskRan.set(true), 15, TimeUnit.MINUTES);

        long startMs = System.currentTimeMillis();
        AppExecutors.shutdown();
        long elapsedMs = System.currentTimeMillis() - startMs;

        assertTrue("Expected shutdown to return promptly without waiting for delayed task (took " + elapsedMs + "ms)",
                elapsedMs < 1000L);
        assertFalse("Delayed task must not execute during shutdown", delayedTaskRan.get());
        assertTrue(AppExecutors.isShuttingDown());
        assertTrue(AppExecutors.scheduler().isShutdown());
    }
}
