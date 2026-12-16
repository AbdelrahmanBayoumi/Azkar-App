package com.bayoumi.services.events;

import com.bayoumi.models.events.HijriEvent;
import com.github.msarhan.ummalqura.calendar.UmmalquraCalendar;
import org.junit.Test;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HijriEventsServiceTest {

    private static LocalDate toGregorian(int hijriYear, int hijriMonthOneBased, int hijriDay) {
        UmmalquraCalendar hijri = new UmmalquraCalendar(hijriYear, hijriMonthOneBased - 1, hijriDay);
        GregorianCalendar gregorian = new GregorianCalendar();
        gregorian.setTime(hijri.getTime());
        return LocalDate.of(
                gregorian.get(Calendar.YEAR),
                gregorian.get(Calendar.MONTH) + 1,
                gregorian.get(Calendar.DAY_OF_MONTH)
        );
    }

    @Test
    public void returnsAllSevenEventsSortedAscendingByDaysRemaining() {
        LocalDate sampleToday = LocalDate.of(2026, 2, 10);
        List<HijriEvent> events = HijriEventsService.getUpcomingEvents(sampleToday, 0);

        assertEquals(7, events.size());
        for (int i = 1; i < events.size(); i++) {
            assertTrue(events.get(i - 1).getDaysRemaining() <= events.get(i).getDaysRemaining());
            assertTrue(events.get(i).getDaysRemaining() >= 0);
        }
    }

    @Test
    public void eventOccurringTodayHasZeroDaysRemainingAndCurrentYear() {
        LocalDate ramadanStart1447 = toGregorian(1447, 9, 1);
        List<HijriEvent> events = HijriEventsService.getUpcomingEvents(ramadanStart1447, 0);

        HijriEvent first = events.get(0);
        assertEquals("hijriEvent.ramadanStart", first.getNameKey());
        assertEquals(1447, first.getHijriYear());
        assertEquals(0, first.getDaysRemaining());
        assertEquals(ramadanStart1447, first.getGregorianDate());
    }

    @Test
    public void pastEventInCurrentHijriYearRollsOverToNextHijriYear() {
        LocalDate dayAfterRamadanStart = toGregorian(1447, 9, 1).plusDays(1);
        List<HijriEvent> events = HijriEventsService.getUpcomingEvents(dayAfterRamadanStart, 0);

        HijriEvent ramadanEvent = events.stream()
                .filter(event -> event.getNameKey().equals("hijriEvent.ramadanStart"))
                .findFirst()
                .orElseThrow(AssertionError::new);

        assertEquals(1448, ramadanEvent.getHijriYear());
        assertTrue(ramadanEvent.getDaysRemaining() > 340);
        assertEquals(toGregorian(1448, 9, 1), ramadanEvent.getGregorianDate());
    }

    @Test
    public void hijriOffsetShiftsEventGregorianDateAndCountdownAccurately() {
        LocalDate baseRamadan = toGregorian(1447, 9, 1);
        LocalDate oneDayBefore = baseRamadan.minusDays(1);

        // Positive +1 offset moves displayed Hijri date 1 day earlier, so 1 Ramadan falls on oneDayBefore.
        List<HijriEvent> plusOffsetEvents = HijriEventsService.getUpcomingEvents(oneDayBefore, 1);
        HijriEvent plusFirst = plusOffsetEvents.get(0);
        assertEquals("hijriEvent.ramadanStart", plusFirst.getNameKey());
        assertEquals(0, plusFirst.getDaysRemaining());
        assertEquals(oneDayBefore, plusFirst.getGregorianDate());

        // Negative -2 offset delays 1 Ramadan by 2 days from baseRamadan.
        List<HijriEvent> minusOffsetEvents = HijriEventsService.getUpcomingEvents(baseRamadan, -2);
        HijriEvent minusRamadan = minusOffsetEvents.stream()
                .filter(event -> event.getNameKey().equals("hijriEvent.ramadanStart"))
                .findFirst()
                .orElseThrow(AssertionError::new);
        assertEquals(2, minusRamadan.getDaysRemaining());
        assertEquals(baseRamadan.plusDays(2), minusRamadan.getGregorianDate());
    }

    @Test
    public void formatsDatesAndCountdownsInArabicAndEnglishBundles() {
        ResourceBundle arBundle = ResourceBundle.getBundle("bundles.language", new Locale("ar"));
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));

        assertEquals("اليوم", HijriEventsService.formatCountdown(0, arBundle));
        assertEquals("غدًا", HijriEventsService.formatCountdown(1, arBundle));
        assertEquals("بعد يومين", HijriEventsService.formatCountdown(2, arBundle));
        assertEquals("بعد 5 أيام", HijriEventsService.formatCountdown(5, arBundle));
        assertEquals("بعد 15 يوم", HijriEventsService.formatCountdown(15, arBundle));

        assertEquals("Today", HijriEventsService.formatCountdown(0, enBundle));
        assertEquals("Tomorrow", HijriEventsService.formatCountdown(1, enBundle));
        assertEquals("In 2 days", HijriEventsService.formatCountdown(2, enBundle));
        assertEquals("In 5 days", HijriEventsService.formatCountdown(5, enBundle));
        assertEquals("In 15 days", HijriEventsService.formatCountdown(15, enBundle));

        HijriEvent event = new HijriEvent("hijriEvent.eidAlFitr", 1447, 10, 1, LocalDate.of(2026, 3, 20), 10);
        String hijriArabic = HijriEventsService.formatHijriDate(event, new Locale("ar"));
        assertTrue("Expected Hijri day & year in: " + hijriArabic,
                hijriArabic.startsWith("01 ") && hijriArabic.endsWith(" 1447") && hijriArabic.contains("شوال"));
        assertEquals("20 March 2026", HijriEventsService.formatGregorianDate(event.getGregorianDate(), Locale.ENGLISH));
    }

    @Test
    public void findEventKeyForHijriDate_returnsExpectedKeyOrNull() {
        assertEquals("hijriEvent.ramadanStart", HijriEventsService.findEventKeyForHijriDate(9, 1));
        assertEquals("hijriEvent.lastTenRamadan", HijriEventsService.findEventKeyForHijriDate(9, 21));
        assertEquals("hijriEvent.arafahDay", HijriEventsService.findEventKeyForHijriDate(12, 9));
        assertNull(HijriEventsService.findEventKeyForHijriDate(9, 15));
    }
}
