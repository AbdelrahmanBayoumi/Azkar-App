package com.bayoumi.services.events;

import com.bayoumi.models.events.HijriEvent;
import com.bayoumi.util.Utility;
import com.github.msarhan.ummalqura.calendar.UmmalquraCalendar;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Comparator;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

public class HijriEventsService {

    private static final class EventDefinition {
        private final String nameKey;
        private final int hijriMonth;
        private final int hijriDay;

        private EventDefinition(String nameKey, int hijriMonth, int hijriDay) {
            this.nameKey = nameKey;
            this.hijriMonth = hijriMonth;
            this.hijriDay = hijriDay;
        }
    }

    private static final List<EventDefinition> ANNUAL_EVENTS = Arrays.asList(
            new EventDefinition("hijriEvent.islamicNewYear", 1, 1),
            new EventDefinition("hijriEvent.ashura", 1, 10),
            new EventDefinition("hijriEvent.ramadanStart", 9, 1),
            new EventDefinition("hijriEvent.lastTenRamadan", 9, 21),
            new EventDefinition("hijriEvent.eidAlFitr", 10, 1),
            new EventDefinition("hijriEvent.arafahDay", 12, 9),
            new EventDefinition("hijriEvent.eidAlAdha", 12, 10)
    );

    private HijriEventsService() {
    }

    /**
     * Cases: event is today (0 days), later this Hijri year, already passed (next Hijri year),
     * positive/negative/zero hijriOffsetDays, and year boundary rollover.
     */
    public static List<HijriEvent> getUpcomingEvents(LocalDate todayGregorian, int hijriOffsetDays) {
        Objects.requireNonNull(todayGregorian, "todayGregorian must not be null");
        UmmalquraCalendar effectiveHijriToday = toUmmalquraCalendar(todayGregorian.plusDays(hijriOffsetDays));
        int baseHijriYear = effectiveHijriToday.get(Calendar.YEAR);

        List<HijriEvent> upcomingEvents = new ArrayList<>(ANNUAL_EVENTS.size());
        for (EventDefinition definition : ANNUAL_EVENTS) {
            upcomingEvents.add(resolveNextOccurrence(definition, baseHijriYear, todayGregorian, hijriOffsetDays));
        }
        upcomingEvents.sort(Comparator.comparingLong(HijriEvent::getDaysRemaining)
                .thenComparingInt(HijriEvent::getHijriMonth)
                .thenComparingInt(HijriEvent::getHijriDay));
        return upcomingEvents;
    }

    public static String findEventKeyForHijriDate(int hijriMonthOneBased, int hijriDay) {
        for (EventDefinition definition : ANNUAL_EVENTS) {
            if (definition.hijriMonth == hijriMonthOneBased && definition.hijriDay == hijriDay) {
                return definition.nameKey;
            }
        }
        return null;
    }

    private static HijriEvent resolveNextOccurrence(EventDefinition definition, int startHijriYear,
                                                    LocalDate todayGregorian, int hijriOffsetDays) {
        int hijriYear = startHijriYear - 1;
        LocalDate eventGregorian;
        do {
            hijriYear++;
            eventGregorian = toGregorianDate(hijriYear, definition.hijriMonth, definition.hijriDay)
                    .minusDays(hijriOffsetDays);
        } while (eventGregorian.isBefore(todayGregorian));
        long daysRemaining = ChronoUnit.DAYS.between(todayGregorian, eventGregorian);
        return new HijriEvent(
                definition.nameKey,
                hijriYear,
                definition.hijriMonth,
                definition.hijriDay,
                eventGregorian,
                daysRemaining
        );
    }

    public static String formatHijriDate(HijriEvent event, Locale locale) {
        UmmalquraCalendar hijriCalendar = new UmmalquraCalendar(
                event.getHijriYear(),
                event.getHijriMonth() - 1,
                event.getHijriDay()
        );
        SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMMM y", locale);
        dateFormat.setCalendar(hijriCalendar);
        return dateFormat.format(hijriCalendar.getTime());
    }

    public static String formatGregorianDate(LocalDate gregorianDate, Locale locale) {
        return gregorianDate.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", locale));
    }

    public static String formatCountdown(long daysRemaining, ResourceBundle bundle) {
        if (daysRemaining <= 0) {
            return Utility.toUTF(bundle.getString("hijriEvents.today"));
        }
        if (daysRemaining == 1) {
            return Utility.toUTF(bundle.getString("hijriEvents.tomorrow"));
        }
        if (daysRemaining == 2) {
            return Utility.toUTF(bundle.getString("hijriEvents.twoDaysRemaining"));
        }
        String templateKey = daysRemaining <= 10 ? "hijriEvents.daysFewRemaining" : "hijriEvents.daysRemaining";
        return String.format(Utility.toUTF(bundle.getString(templateKey)), daysRemaining);
    }

    private static UmmalquraCalendar toUmmalquraCalendar(LocalDate date) {
        // Noon avoids midnight DST transition shifts when mapping Calendar to UmmalquraCalendar.
        GregorianCalendar gregorian = new GregorianCalendar(date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth(), 12, 0);
        UmmalquraCalendar hijri = new UmmalquraCalendar();
        hijri.setTime(gregorian.getTime());
        return hijri;
    }

    private static LocalDate toGregorianDate(int hijriYear, int hijriMonthOneBased, int hijriDay) {
        UmmalquraCalendar hijri = new UmmalquraCalendar(hijriYear, hijriMonthOneBased - 1, hijriDay);
        GregorianCalendar gregorian = new GregorianCalendar();
        gregorian.setTime(hijri.getTime());
        return LocalDate.of(
                gregorian.get(Calendar.YEAR),
                gregorian.get(Calendar.MONTH) + 1,
                gregorian.get(Calendar.DAY_OF_MONTH)
        );
    }
}
