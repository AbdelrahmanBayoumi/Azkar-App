package com.bayoumi.services.reminders;

import com.bayoumi.util.Logger;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ReminderUtil {
    public static final Duration DEFAULT_GRACE_WINDOW = Duration.ofMinutes(2);

    private static ReminderUtil instance = null;

    private final Clock clock;
    private final long graceSeconds;
    private final List<Reminder> reminderList = new ArrayList<>();
    private final Set<String> firedOccurrenceKeys = new HashSet<>();
    private Long lastCheckEpochSecond = null;

    private ReminderUtil() {
        this(Clock.systemDefaultZone(), DEFAULT_GRACE_WINDOW);
    }

    public ReminderUtil(Clock clock, Duration graceWindow) {
        this.clock = clock;
        this.graceSeconds = Math.max(0L, graceWindow.getSeconds());
    }

    public static synchronized ReminderUtil getInstance() {
        if (instance == null) {
            instance = new ReminderUtil();
        }
        return instance;
    }

    public synchronized void add(Reminder reminder) {
        reminderList.add(reminder);
    }

    public synchronized void addAll(List<Reminder> reminders) {
        reminderList.addAll(reminders);
    }

    public void validate() {
        validate(clock.instant());
    }

    public void validate(Date date) {
        if (date == null) {
            return;
        }
        validate(date.toInstant());
    }

    public void validate(Instant now) {
        if (now == null) {
            return;
        }
        final List<Reminder> dueReminders = collectDueReminders(now.getEpochSecond());
        for (Reminder reminder : dueReminders) {
            Logger.debug("reminder: " + reminder);
            try {
                reminder.getCallback().run();
            } catch (Exception ex) {
                Logger.error("Reminder callback failed", ex, ReminderUtil.class.getName() + ".validate()");
            }
        }
    }

    private synchronized List<Reminder> collectDueReminders(long nowEpoch) {
        final List<Reminder> due = new ArrayList<>();
        final Long previousEpoch = lastCheckEpochSecond;
        final long expiryCutoff = nowEpoch - graceSeconds;
        firedOccurrenceKeys.removeIf(key -> {
            int sep = key.lastIndexOf('@');
            if (sep < 0) {
                return true;
            }
            try {
                return Long.parseLong(key.substring(sep + 1)) < expiryCutoff;
            } catch (NumberFormatException ex) {
                return true;
            }
        });

        for (Reminder reminder : reminderList) {
            if (reminder == null || reminder.getDate() == null || reminder.getCallback() == null) {
                continue;
            }
            final long scheduledEpoch = reminder.getDate().getTime() / 1000L;
            if (!isDue(scheduledEpoch, nowEpoch, previousEpoch)) {
                continue;
            }
            final String occurrenceKey = reminder.getId() + "@" + scheduledEpoch;
            if (firedOccurrenceKeys.add(occurrenceKey)) {
                due.add(reminder);
            }
        }

        // Reset on backward wall-clock steps so unfired reminders still fire on schedule;
        // firedOccurrenceKeys prevents replaying reminders that already fired.
        lastCheckEpochSecond = nowEpoch;
        return due;
    }

    private boolean isDue(long scheduledEpoch, long nowEpoch, Long previousEpoch) {
        if (nowEpoch < scheduledEpoch) {
            return false;
        }
        if ((nowEpoch - scheduledEpoch) > graceSeconds) {
            return false;
        }
        if (previousEpoch == null) {
            return nowEpoch == scheduledEpoch;
        }
        return scheduledEpoch > previousEpoch;
    }

    /**
     * Replaces the scheduled reminders while preserving clock history and deduplication state
     * across settings reloads so reminders inside the grace window are neither missed nor duplicated.
     */
    public synchronized void replaceReminders(List<Reminder> reminders) {
        reminderList.clear();
        if (reminders != null) {
            reminderList.addAll(reminders);
        }
    }

    public synchronized void clear() {
        reminderList.clear();
        firedOccurrenceKeys.clear();
        lastCheckEpochSecond = null;
    }
}
