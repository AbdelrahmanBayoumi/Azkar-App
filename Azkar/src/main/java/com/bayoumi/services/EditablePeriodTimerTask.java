package com.bayoumi.services;

import com.bayoumi.util.Logger;
import com.bayoumi.util.concurrent.AppExecutors;

import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Repeatable task with a modifiable execution period backed by a {@link ScheduledExecutorService}.
 */
public class EditablePeriodTimerTask implements Runnable {

    private final Runnable task;
    private final Supplier<Long> period;
    private final ScheduledExecutorService scheduler;
    private ScheduledFuture<?> scheduledFuture;

    public EditablePeriodTimerTask(Runnable task, Supplier<Long> period) {
        this(task, period, AppExecutors.scheduler());
    }

    public EditablePeriodTimerTask(Runnable task, Supplier<Long> period, ScheduledExecutorService scheduler) {
        this.task = Objects.requireNonNull(task, "task must not be null");
        this.period = Objects.requireNonNull(period, "period must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
    }

    public final synchronized void updateTimer() {
        Long p = Objects.requireNonNull(period.get(), "period value must not be null");
        if (p <= 0L) {
            throw new IllegalArgumentException("period must be positive: " + p);
        }
        Logger.debug(String.format("Period set to: %d s", p / 1000));
        stopTask();
        scheduledFuture = scheduler.scheduleWithFixedDelay(this, p, p, TimeUnit.MILLISECONDS);
    }

    public synchronized void stopTask() {
        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
            scheduledFuture = null;
        }
    }

    @Override
    public void run() {
        try {
            task.run();
        } catch (Throwable ex) {
            Logger.error("Periodic task failed", ex, getClass().getName() + ".run()");
        }
        Logger.debug("run():- " + Thread.currentThread().getName());
    }
}
