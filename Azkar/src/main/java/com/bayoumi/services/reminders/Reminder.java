package com.bayoumi.services.reminders;

import java.util.Date;

public class Reminder {
    private final String id;
    private Date date;
    private Runnable callback;

    public Reminder(Date date, Runnable callback) {
        this("reminder-" + System.identityHashCode(callback) + "-" + date.getTime(), date, callback);
    }

    public Reminder(String id, Date date, Runnable callback) {
        this.id = id;
        this.date = date;
        this.callback = callback;
    }

    public String getId() {
        return id;
    }

    public Date getDate() {
        return date;
    }

    public void setDate(Date date) {
        this.date = date;
    }

    public Runnable getCallback() {
        return callback;
    }

    public void setCallback(Runnable callback) {
        this.callback = callback;
    }

    @Override
    public String toString() {
        return "Reminder " + id + " {" + "date=" + date + '}';
    }
}
