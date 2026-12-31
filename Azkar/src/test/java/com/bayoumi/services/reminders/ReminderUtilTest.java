package com.bayoumi.services.reminders;

import org.junit.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;

public class ReminderUtilTest {

    private static final Instant BASE = Instant.parse("2026-12-30T10:00:00Z");

    private ReminderUtil createScheduler(Duration graceWindow) {
        return new ReminderUtil(Clock.fixed(BASE, ZoneOffset.UTC), graceWindow);
    }

    @Test
    public void firesOnExactSecondAndDeduplicatesRepeatedChecks() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger count = new AtomicInteger();
        util.add(new Reminder("prayer:dhuhr", Date.from(BASE), count::incrementAndGet));

        util.validate(BASE);
        util.validate(BASE);
        util.validate(BASE.plusMillis(500));

        assertEquals(1, count.get());
    }

    @Test
    public void firesReminderWhenClockTickIsDelayedWithinGraceWindow() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger count = new AtomicInteger();
        Instant dhuhr = BASE.plusSeconds(10);
        util.add(new Reminder("prayer:dhuhr", Date.from(dhuhr), count::incrementAndGet));

        util.validate(BASE);
        // Simulate busy FX thread skipping the exact second (10:00:10).
        util.validate(dhuhr.plusSeconds(5));
        util.validate(dhuhr.plusSeconds(6));

        assertEquals(1, count.get());
    }

    @Test
    public void skipsReminderAfterLongSleepBeyondGraceWindow() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger count = new AtomicInteger();
        Instant dhuhr = BASE.plusSeconds(10);
        util.add(new Reminder("prayer:dhuhr", Date.from(dhuhr), count::incrementAndGet));

        util.validate(BASE);
        // Simulate waking up 5 minutes later.
        util.validate(dhuhr.plusSeconds(300));

        assertEquals(0, count.get());
    }

    @Test
    public void doesNotReplayPastReminderOnFirstCheckAfterStartup() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger count = new AtomicInteger();
        Instant pastPrayer = BASE.minusSeconds(30);
        util.add(new Reminder("prayer:dhuhr", Date.from(pastPrayer), count::incrementAndGet));

        util.validate(BASE);

        assertEquals(0, count.get());
    }

    @Test
    public void replaceRemindersPreservesClockHistoryAndDeduplication() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger count = new AtomicInteger();
        Instant dhuhr = BASE.plusSeconds(10);
        util.add(new Reminder("prayer:dhuhr", Date.from(dhuhr), count::incrementAndGet));

        util.validate(BASE);
        // Simulate settings reload before a delayed tick.
        util.replaceReminders(Collections.singletonList(
                new Reminder("prayer:dhuhr", Date.from(dhuhr), count::incrementAndGet)));
        util.validate(dhuhr.plusSeconds(5));
        assertEquals(1, count.get());

        // Reloading again in the same second must not duplicate the fired reminder.
        util.replaceReminders(Collections.singletonList(
                new Reminder("prayer:dhuhr", Date.from(dhuhr), count::incrementAndGet)));
        util.validate(dhuhr.plusSeconds(5));
        assertEquals(1, count.get());
    }

    @Test
    public void firesUnfiredReminderAfterBackwardClockStepWithoutDuplicatingFiredOnes() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger fired = new AtomicInteger();
        AtomicInteger pending = new AtomicInteger();
        Instant first = BASE;
        Instant second = BASE.plusSeconds(180);
        util.add(new Reminder("first", Date.from(first), fired::incrementAndGet));
        util.add(new Reminder("second", Date.from(second), pending::incrementAndGet));

        util.validate(first);
        assertEquals(1, fired.get());

        // Jump strictly beyond the 2-minute grace window of `second`, then step back before `second`.
        util.validate(BASE.plusSeconds(400));
        assertEquals(0, pending.get());
        util.validate(BASE.plusSeconds(10));
        util.validate(second);

        assertEquals(1, fired.get());
        assertEquals(1, pending.get());

        // Stepping backward within `first`'s grace window must not re-fire `first`.
        ReminderUtil dedupCheck = createScheduler(Duration.ofMinutes(2));
        AtomicInteger firstAgain = new AtomicInteger();
        dedupCheck.add(new Reminder("first", Date.from(first), firstAgain::incrementAndGet));
        dedupCheck.validate(first);
        dedupCheck.validate(first.plusSeconds(10));
        dedupCheck.validate(first.minusSeconds(5));
        dedupCheck.validate(first);
        assertEquals(1, firstAgain.get());
    }

    @Test
    public void isolatesCallbackExceptionsSoSubsequentRemindersStillFire() {
        ReminderUtil util = createScheduler(Duration.ofMinutes(2));
        AtomicInteger secondCount = new AtomicInteger();
        util.add(new Reminder("first", Date.from(BASE), () -> {
            throw new RuntimeException("boom");
        }));
        util.add(new Reminder("second", Date.from(BASE), secondCount::incrementAndGet));

        util.validate(BASE);

        assertEquals(1, secondCount.get());
    }
}
