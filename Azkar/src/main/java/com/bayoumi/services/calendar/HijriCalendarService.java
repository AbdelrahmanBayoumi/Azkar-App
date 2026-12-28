package com.bayoumi.services.calendar;

import com.github.msarhan.ummalqura.calendar.UmmalquraCalendar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;

public class HijriCalendarService {

    public static final int MONTHS_IN_YEAR = 12;
    public static final int DAYS_IN_WEEK = 7;

    static final int[] WEEKDAY_ORDER = {
            Calendar.SATURDAY,
            Calendar.SUNDAY,
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY
    };

    public static final class HijriDayCell {
        private final int hijriDay;
        private final int gregorianYear;
        private final int gregorianMonth;
        private final int gregorianDay;
        private final int dayOfWeek;
        private final boolean today;
        private final boolean friday;

        public HijriDayCell(int hijriDay, int gregorianYear, int gregorianMonth, int gregorianDay,
                            int dayOfWeek, boolean today) {
            this.hijriDay = hijriDay;
            this.gregorianYear = gregorianYear;
            this.gregorianMonth = gregorianMonth;
            this.gregorianDay = gregorianDay;
            this.dayOfWeek = dayOfWeek;
            this.today = today;
            this.friday = dayOfWeek == Calendar.FRIDAY;
        }

        public int getHijriDay() {
            return hijriDay;
        }

        public int getGregorianYear() {
            return gregorianYear;
        }

        public int getGregorianMonth() {
            return gregorianMonth;
        }

        public int getGregorianDay() {
            return gregorianDay;
        }

        public int getDayOfWeek() {
            return dayOfWeek;
        }

        public boolean isToday() {
            return today;
        }

        public boolean isFriday() {
            return friday;
        }
    }

    public static final class HijriMonth {
        private final int year;
        private final int month;
        private final int leadingEmptyCells;
        private final List<HijriDayCell> days;

        public HijriMonth(int year, int month, int leadingEmptyCells, List<HijriDayCell> days) {
            this.year = year;
            this.month = month;
            this.leadingEmptyCells = leadingEmptyCells;
            this.days = Collections.unmodifiableList(days);
        }

        public int getYear() {
            return year;
        }

        public int getMonth() {
            return month;
        }

        public int getLeadingEmptyCells() {
            return leadingEmptyCells;
        }

        public List<HijriDayCell> getDays() {
            return days;
        }
    }

    public static int[] currentHijriDate(Date baseDate, int hijriOffsetDays) {
        final GregorianCalendar gregorian = new GregorianCalendar();
        gregorian.setTime(baseDate);
        gregorian.add(Calendar.DAY_OF_MONTH, hijriOffsetDays);
        final UmmalquraCalendar hijri = new UmmalquraCalendar();
        hijri.setTime(gregorian.getTime());
        return new int[]{
                hijri.get(Calendar.YEAR),
                hijri.get(Calendar.MONTH),
                hijri.get(Calendar.DAY_OF_MONTH)
        };
    }

    public static int[] shiftMonth(int year, int month, int deltaMonths) {
        final int totalMonths = year * MONTHS_IN_YEAR + month + deltaMonths;
        final int newYear = Math.floorDiv(totalMonths, MONTHS_IN_YEAR);
        final int newMonth = Math.floorMod(totalMonths, MONTHS_IN_YEAR);
        return new int[]{newYear, newMonth};
    }

    public static HijriMonth buildMonth(int hijriYear, int hijriMonth,
                                        int todayHijriYear, int todayHijriMonth, int todayHijriDay) {
        final UmmalquraCalendar firstDay = new UmmalquraCalendar(hijriYear, hijriMonth, 1);
        final int length = firstDay.lengthOfMonth();
        final List<HijriDayCell> days = new ArrayList<>(length);
        int leadingEmpty = 0;

        final GregorianCalendar greg = new GregorianCalendar();
        for (int day = 1; day <= length; day++) {
            final UmmalquraCalendar cal = (day == 1) ? firstDay : new UmmalquraCalendar(hijriYear, hijriMonth, day);
            greg.setTime(cal.getTime());
            final int dow = greg.get(Calendar.DAY_OF_WEEK);
            if (day == 1) {
                leadingEmpty = weekdayIndex(dow);
            }
            final boolean isToday = hijriYear == todayHijriYear
                    && hijriMonth == todayHijriMonth
                    && day == todayHijriDay;
            days.add(new HijriDayCell(
                    day,
                    greg.get(Calendar.YEAR),
                    greg.get(Calendar.MONTH) + 1,
                    greg.get(Calendar.DAY_OF_MONTH),
                    dow,
                    isToday
            ));
        }
        return new HijriMonth(hijriYear, hijriMonth, leadingEmpty, days);
    }

    static int weekdayIndex(int calendarDayOfWeek) {
        for (int i = 0; i < WEEKDAY_ORDER.length; i++) {
            if (WEEKDAY_ORDER[i] == calendarDayOfWeek) {
                return i;
            }
        }
        return 0;
    }

    public static String formatHijriMonthYear(int hijriYear, int hijriMonth, String localeCode) {
        final UmmalquraCalendar cal = new UmmalquraCalendar(hijriYear, hijriMonth, 1);
        final SimpleDateFormat format = new SimpleDateFormat("MMMM y", new Locale(localeCode));
        format.setCalendar(cal);
        return format.format(cal.getTime());
    }

    public static String formatGregorianSpan(HijriMonth month, String localeCode) {
        if (month.getDays().isEmpty()) {
            return "";
        }
        final HijriDayCell first = month.getDays().get(0);
        final HijriDayCell last = month.getDays().get(month.getDays().size() - 1);
        final Locale locale = new Locale(localeCode);
        final SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM", locale);
        final SimpleDateFormat monthYearFormat = new SimpleDateFormat("MMMM y", locale);

        final GregorianCalendar firstCal = new GregorianCalendar(first.getGregorianYear(), first.getGregorianMonth() - 1, first.getGregorianDay());
        final GregorianCalendar lastCal = new GregorianCalendar(last.getGregorianYear(), last.getGregorianMonth() - 1, last.getGregorianDay());

        if (first.getGregorianYear() == last.getGregorianYear() && first.getGregorianMonth() == last.getGregorianMonth()) {
            return monthYearFormat.format(firstCal.getTime());
        }
        if (first.getGregorianYear() == last.getGregorianYear()) {
            return monthFormat.format(firstCal.getTime()) + " - " + monthYearFormat.format(lastCal.getTime());
        }
        return monthYearFormat.format(firstCal.getTime()) + " - " + monthYearFormat.format(lastCal.getTime());
    }

    public static String[] weekdayShortNames(String localeCode) {
        final Locale locale = new Locale(localeCode);
        final String pattern = "ar".equals(locale.getLanguage()) ? "EEEE" : "EEE";
        final SimpleDateFormat format = new SimpleDateFormat(pattern, locale);
        final GregorianCalendar cal = new GregorianCalendar(2026, Calendar.JANUARY, 3); // Saturday
        final String[] names = new String[DAYS_IN_WEEK];
        for (int i = 0; i < DAYS_IN_WEEK; i++) {
            names[i] = format.format(cal.getTime());
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return names;
    }
}
