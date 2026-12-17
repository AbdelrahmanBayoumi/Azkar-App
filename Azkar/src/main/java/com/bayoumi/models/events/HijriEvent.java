package com.bayoumi.models.events;

import java.time.LocalDate;

public class HijriEvent {
    private final String nameKey;
    private final int hijriYear;
    private final int hijriMonth;
    private final int hijriDay;
    private final LocalDate gregorianDate;
    private final long daysRemaining;

    public HijriEvent(String nameKey, int hijriYear, int hijriMonth, int hijriDay,
                      LocalDate gregorianDate, long daysRemaining) {
        this.nameKey = nameKey;
        this.hijriYear = hijriYear;
        this.hijriMonth = hijriMonth;
        this.hijriDay = hijriDay;
        this.gregorianDate = gregorianDate;
        this.daysRemaining = daysRemaining;
    }

    public String getNameKey() {
        return nameKey;
    }

    public int getHijriYear() {
        return hijriYear;
    }

    public int getHijriMonth() {
        return hijriMonth;
    }

    public int getHijriDay() {
        return hijriDay;
    }

    public LocalDate getGregorianDate() {
        return gregorianDate;
    }

    public long getDaysRemaining() {
        return daysRemaining;
    }
}
