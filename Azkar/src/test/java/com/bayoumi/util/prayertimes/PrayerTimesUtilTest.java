package com.bayoumi.util.prayertimes;

import com.batoulapps.adhan.PrayerTimes;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public class PrayerTimesUtilTest {

    private static final int[] NO_ADJUSTMENTS = {0, 0, 0, 0, 0, 0};

    private TimeZone originalTimeZone;
    private Locale originalLocale;

    @Before
    public void setUp() {
        originalTimeZone = TimeZone.getDefault();
        originalLocale = Locale.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        Locale.setDefault(Locale.US);
    }

    @After
    public void tearDown() {
        TimeZone.setDefault(originalTimeZone);
        Locale.setDefault(originalLocale);
    }

    @Test
    public void calculate_returnsKnownCairoTimes() {
        PrayerTimes prayerTimes = calculateCairo(utcDate("2026-06-15T12:00:00Z"), false, NO_ADJUSTMENTS);

        assertUtcTime(prayerTimes.fajr, "2026-06-15T01:08:00Z");
        assertUtcTime(prayerTimes.sunrise, "2026-06-15T02:53:00Z");
        assertUtcTime(prayerTimes.dhuhr, "2026-06-15T09:57:00Z");
        assertUtcTime(prayerTimes.asr, "2026-06-15T13:31:00Z");
        assertUtcTime(prayerTimes.maghrib, "2026-06-15T16:58:00Z");
        assertUtcTime(prayerTimes.isha, "2026-06-15T18:31:00Z");
    }

    @Test
    public void calculate_appliesEachPrayerAdjustmentToItsOwnPrayer() {
        Date date = utcDate("2026-06-15T12:00:00Z");
        PrayerTimes base = calculateCairo(date, false, NO_ADJUSTMENTS);
        PrayerTimes adjusted = calculateCairo(date, false, new int[]{5, -2, 3, -4, 6, -7});

        assertShiftSeconds(base.fajr, adjusted.fajr, 5 * 60);
        assertShiftSeconds(base.sunrise, adjusted.sunrise, -2 * 60);
        assertShiftSeconds(base.dhuhr, adjusted.dhuhr, 3 * 60);
        assertShiftSeconds(base.asr, adjusted.asr, -4 * 60);
        assertShiftSeconds(base.maghrib, adjusted.maghrib, 6 * 60);
        assertShiftSeconds(base.isha, adjusted.isha, -7 * 60);
    }

    @Test
    public void calculate_summerTimingAddsExactlyOneHour() {
        Date date = utcDate("2026-06-15T12:00:00Z");
        PrayerTimes base = calculateCairo(date, false, NO_ADJUSTMENTS);
        PrayerTimes summer = calculateCairo(date, true, NO_ADJUSTMENTS);

        assertShiftSeconds(base.fajr, summer.fajr, 60 * 60);
        assertShiftSeconds(base.sunrise, summer.sunrise, 60 * 60);
        assertShiftSeconds(base.dhuhr, summer.dhuhr, 60 * 60);
        assertShiftSeconds(base.asr, summer.asr, 60 * 60);
        assertShiftSeconds(base.maghrib, summer.maghrib, 60 * 60);
        assertShiftSeconds(base.isha, summer.isha, 60 * 60);
    }

    @Test
    public void calculate_usesDaylightSavingOffsetOnSpringForwardDay() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        PrayerTimes prayerTimes = calculateNewYork(localDate(2026, 3, 8, 12, 0), false);

        assertLocalTime(prayerTimes.fajr, "2026-03-08 06:04 EDT");
        assertLocalTime(prayerTimes.sunrise, "2026-03-08 07:19 EDT");
        assertLocalTime(prayerTimes.dhuhr, "2026-03-08 13:08 EDT");
        assertLocalTime(prayerTimes.asr, "2026-03-08 16:23 EDT");
        assertLocalTime(prayerTimes.maghrib, "2026-03-08 18:55 EDT");
        assertLocalTime(prayerTimes.isha, "2026-03-08 20:10 EDT");
    }

    @Test
    public void calculate_usesTheLocalCalendarDateLateOnFallBackDay() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        PrayerTimes prayerTimes = calculateNewYork(localDate(2026, 11, 1, 23, 30), false);

        assertLocalTime(prayerTimes.fajr, "2026-11-01 05:10 EST");
        assertLocalTime(prayerTimes.sunrise, "2026-11-01 06:26 EST");
        assertLocalTime(prayerTimes.dhuhr, "2026-11-01 11:41 EST");
        assertLocalTime(prayerTimes.asr, "2026-11-01 14:28 EST");
        assertLocalTime(prayerTimes.maghrib, "2026-11-01 16:52 EST");
        assertLocalTime(prayerTimes.isha, "2026-11-01 18:09 EST");
    }

    private static PrayerTimes calculateCairo(Date date, boolean summerTiming, int[] adjustments) {
        return PrayerTimesUtil.calculate(30.0444, 31.2357, "EGYPTIAN", 0, summerTiming, adjustments, date);
    }

    private static PrayerTimes calculateNewYork(Date date, boolean summerTiming) {
        return PrayerTimesUtil.calculate(40.7128, -74.0060, "NORTH_AMERICA", 0, summerTiming, NO_ADJUSTMENTS, date);
    }

    private static Date utcDate(String isoInstant) {
        return Date.from(Instant.parse(isoInstant));
    }

    private static Date localDate(int year, int month, int day, int hour, int minute) {
        Calendar calendar = new GregorianCalendar(TimeZone.getTimeZone("America/New_York"));
        calendar.clear();
        calendar.set(year, month - 1, day, hour, minute, 0);
        return calendar.getTime();
    }

    private static void assertUtcTime(Date actual, String expectedIsoInstant) {
        Assert.assertEquals(expectedIsoInstant,
                TimeUnit.MILLISECONDS.toSeconds(actual.getTime()),
                Instant.parse(expectedIsoInstant).getEpochSecond());
    }

    private static void assertShiftSeconds(Date base, Date adjusted, int expectedShiftSeconds) {
        long baseSeconds = TimeUnit.MILLISECONDS.toSeconds(base.getTime());
        long adjustedSeconds = TimeUnit.MILLISECONDS.toSeconds(adjusted.getTime());
        Assert.assertEquals("unexpected shift", expectedShiftSeconds, adjustedSeconds - baseSeconds);
    }

    private static void assertLocalTime(Date actual, String expected) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm z", Locale.US);
        formatter.setTimeZone(TimeZone.getTimeZone("America/New_York"));
        Assert.assertEquals(expected, formatter.format(actual));
    }
}
