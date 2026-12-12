package com.bayoumi.services.prayertimes;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.CalculationParameters;
import com.batoulapps.adhan.Coordinates;
import com.batoulapps.adhan.Madhab;
import com.batoulapps.adhan.PrayerTimes;
import com.batoulapps.adhan.data.DateComponents;
import com.bayoumi.services.prayertimes.PrayerTimesIcsExporter.DateRange;
import com.bayoumi.services.prayertimes.PrayerTimesIcsExporter.ExportRequest;
import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PrayerTimesIcsExporterTest {

    private static final ZoneId CAIRO_ZONE = ZoneId.of("Africa/Cairo");
    private static final DateTimeFormatter ICS_DT_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

    private PrayerTimes calculateSamplePrayerTimes(LocalDate date, boolean summerTiming, int dhuhrOffsetMinutes) {
        Coordinates cairo = new Coordinates(30.0444, 31.2357);
        CalculationParameters params = CalculationMethod.EGYPTIAN.getParameters();
        params.madhab = Madhab.SHAFI;
        params.adjustments.dhuhr = dhuhrOffsetMinutes;
        DateComponents components = new DateComponents(date.getYear(), date.getMonthValue(), date.getDayOfMonth());
        PrayerTimes prayerTimes = new PrayerTimes(cairo, components, params);
        if (summerTiming) {
            long oneHourMs = 60L * 60L * 1000L;
            prayerTimes.fajr.setTime(prayerTimes.fajr.getTime() + oneHourMs);
            prayerTimes.sunrise.setTime(prayerTimes.sunrise.getTime() + oneHourMs);
            prayerTimes.dhuhr.setTime(prayerTimes.dhuhr.getTime() + oneHourMs);
            prayerTimes.asr.setTime(prayerTimes.asr.getTime() + oneHourMs);
            prayerTimes.maghrib.setTime(prayerTimes.maghrib.getTime() + oneHourMs);
            prayerTimes.isha.setTime(prayerTimes.isha.getTime() + oneHourMs);
        }
        return prayerTimes;
    }

    @Test
    public void exportsFiveEventsPerDayWithTwentyMinuteDurationAndNoValarmOrMeetLinks() {
        LocalDate thursday = LocalDate.of(2026, 3, 12);
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));
        ExportRequest request = new ExportRequest(
                DateRange.of(thursday, thursday),
                CAIRO_ZONE,
                "Cairo, Egypt",
                enBundle
        );

        PrayerTimes sampleTimes = calculateSamplePrayerTimes(thursday, false, 0);
        String ics = PrayerTimesIcsExporter.buildIcs(request, date -> sampleTimes);

        assertEquals(5, countOccurrences(ics, "BEGIN:VEVENT"));
        assertEquals(5, countOccurrences(ics, "TRANSP:OPAQUE"));
        assertFalse(ics.contains("VALARM"));
        assertFalse(ics.contains("Sunrise"));
        assertFalse(ics.contains("Middle of the night"));
        assertFalse(ics.contains("Last third of the night"));
        assertFalse(ics.toLowerCase(Locale.ROOT).contains("meet.google"));
        assertFalse(ics.toLowerCase(Locale.ROOT).contains("teams.microsoft"));
        assertTrue(ics.contains("LOCATION:Cairo\\, Egypt\r\n"));

        LocalDateTime expectedFajrStart = LocalDateTime.ofInstant(sampleTimes.fajr.toInstant(), CAIRO_ZONE);
        LocalDateTime expectedFajrEnd = expectedFajrStart.plusMinutes(20);
        assertTrue(ics.contains("DTSTART;TZID=Africa/Cairo:" + ICS_DT_FORMAT.format(expectedFajrStart) + "\r\n"));
        assertTrue(ics.contains("DTEND;TZID=Africa/Cairo:" + ICS_DT_FORMAT.format(expectedFajrEnd) + "\r\n"));
    }

    @Test
    public void titlesDhuhrAsJummahOnFridayInBothArabicAndEnglish() {
        LocalDate friday = LocalDate.of(2026, 3, 13);
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));
        ResourceBundle arBundle = ResourceBundle.getBundle("bundles.language", new Locale("ar"));

        ExportRequest enRequest = new ExportRequest(DateRange.of(friday, friday), CAIRO_ZONE, "Cairo", enBundle);
        ExportRequest arRequest = new ExportRequest(DateRange.of(friday, friday), CAIRO_ZONE, "Cairo", arBundle);

        String enIcs = PrayerTimesIcsExporter.buildIcs(enRequest, d -> calculateSamplePrayerTimes(d, false, 0));
        String arIcs = PrayerTimesIcsExporter.buildIcs(arRequest, d -> calculateSamplePrayerTimes(d, false, 0));

        assertTrue(enIcs.contains("SUMMARY:Jummah\r\n"));
        assertFalse(enIcs.contains("SUMMARY:Dhuhr\r\n"));
        assertTrue(arIcs.contains("SUMMARY:الجمعة\r\n"));
        assertFalse(arIcs.contains("SUMMARY:الظهر\r\n"));
    }

    @Test
    public void reflectsSummerTimingAndManualAdjustmentAndKeepsStableUids() {
        LocalDate day = LocalDate.of(2026, 7, 1);
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));
        ExportRequest request = new ExportRequest(DateRange.of(day, day), CAIRO_ZONE, "Cairo", enBundle);

        PrayerTimes base = calculateSamplePrayerTimes(day, false, 0);
        PrayerTimes adjusted = calculateSamplePrayerTimes(day, true, 5);

        String baseIcs = PrayerTimesIcsExporter.buildIcs(request, d -> base);
        String adjustedIcs = PrayerTimesIcsExporter.buildIcs(request, d -> adjusted);

        LocalDateTime expectedAdjustedDhuhr = LocalDateTime.ofInstant(base.dhuhr.toInstant(), CAIRO_ZONE)
                .plusHours(1)
                .plusMinutes(5);
        assertTrue(adjustedIcs.contains("DTSTART;TZID=Africa/Cairo:" + ICS_DT_FORMAT.format(expectedAdjustedDhuhr)));
        assertTrue(baseIcs.contains("UID:azkar-prayer-20260701-dhuhr@azkar.app\r\n"));
        assertTrue(adjustedIcs.contains("UID:azkar-prayer-20260701-dhuhr@azkar.app\r\n"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsRangeLongerThan366Days() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        DateRange.of(start, start.plusDays(366));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsEndDateBeforeStartDate() {
        LocalDate start = LocalDate.of(2026, 5, 10);
        DateRange.of(start, start.minusDays(1));
    }

    @Test
    public void acceptsExact366DayRange() {
        LocalDate start = LocalDate.of(2024, 1, 1);
        DateRange range = DateRange.of(start, start.plusDays(365));
        assertEquals(start, range.getStartDate());
        assertEquals(start.plusDays(365), range.getEndDate());
    }

    @Test
    public void includesRfc5545VtimezoneForFixedAndDstZones() {
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));

        ExportRequest utcRequest = new ExportRequest(
                DateRange.of(LocalDate.of(2026, 3, 12), LocalDate.of(2026, 3, 12)),
                ZoneId.of("UTC"),
                "Greenwich",
                enBundle
        );
        String utcIcs = PrayerTimesIcsExporter.buildIcs(utcRequest,
                d -> calculateSamplePrayerTimes(d, false, 0));
        assertTrue(utcIcs.contains("BEGIN:VTIMEZONE\r\nTZID:UTC\r\n"));
        assertTrue(utcIcs.contains("TZOFFSETFROM:+0000\r\nTZOFFSETTO:+0000\r\n"));

        ZoneId nyZone = ZoneId.of("America/New_York");
        ExportRequest nyDstRequest = new ExportRequest(
                DateRange.of(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 15)),
                nyZone,
                "New York",
                enBundle
        );
        String nyIcs = PrayerTimesIcsExporter.buildIcs(nyDstRequest,
                d -> calculateSamplePrayerTimes(d, false, 0));
        assertTrue(nyIcs.contains("BEGIN:VTIMEZONE\r\nTZID:America/New_York\r\n"));
        assertTrue(nyIcs.contains("BEGIN:STANDARD\r\n"));
        assertTrue(nyIcs.contains("BEGIN:DAYLIGHT\r\n"));
        assertTrue(nyIcs.contains("END:VTIMEZONE\r\n"));
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) != -1) {
            count++;
            index += token.length();
        }
        return count;
    }
}
