package com.bayoumi.services;

import org.junit.After;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EditablePeriodTimerTaskTest {

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    @After
    public void tearDown() {
        scheduler.shutdownNow();
    }

    @Test
    public void updateTimerReplacesPreviousScheduleAndSurvivesException() throws Exception {
        AtomicLong periodMs = new AtomicLong(30L);
        AtomicInteger calls = new AtomicInteger();
        CountDownLatch latch = new CountDownLatch(3);

        EditablePeriodTimerTask task = new EditablePeriodTimerTask(() -> {
            int n = calls.incrementAndGet();
            latch.countDown();
            if (n == 1) {
                throw new RuntimeException("transient failure");
            }
        }, periodMs::get, scheduler);

        task.updateTimer();
        // Rescheduling must cancel the prior future cleanly without leaking threads.
        periodMs.set(20L);
        task.updateTimer();

        assertTrue("Task should keep running even after throwing", latch.await(2, TimeUnit.SECONDS));
        task.stopTask();
        // Drain any in-flight execution before sampling calls.
        scheduler.submit(() -> {
        }).get(1, TimeUnit.SECONDS);

        int countAfterStop = calls.get();
        Thread.sleep(100L);
        assertEquals("Task must not run after stopTask()", countAfterStop, calls.get());
    }
}
