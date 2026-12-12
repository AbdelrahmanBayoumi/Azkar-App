package com.bayoumi.services.calendar;

import com.bayoumi.services.calendar.HijriCalendarService.HijriDayCell;
import com.bayoumi.services.calendar.HijriCalendarService.HijriMonth;
import org.junit.Assert;
import org.junit.Test;

import java.util.Calendar;
import java.util.GregorianCalendar;

public class HijriCalendarServiceTest {

    @Test
    public void shiftMonth_handlesYearRolloversForwardAndBackward() {
        Assert.assertArrayEquals(new int[]{1448, 0}, HijriCalendarService.shiftMonth(1447, 11, 1));
        Assert.assertArrayEquals(new int[]{1446, 11}, HijriCalendarService.shiftMonth(1447, 0, -1));
        Assert.assertArrayEquals(new int[]{1447, 5}, HijriCalendarService.shiftMonth(1447, 4, 1));
    }

    @Test
    public void buildMonth_returns29Or30DaysAndMarksSingleToday() {
        HijriMonth month = HijriCalendarService.buildMonth(1447, 8, 1447, 8, 15);
        int size = month.getDays().size();
        Assert.assertTrue("Hijri month must have 29 or 30 days, got " + size, size == 29 || size == 30);
        Assert.assertTrue(month.getLeadingEmptyCells() >= 0 && month.getLeadingEmptyCells() < 7);

        int todayCount = 0;
        int fridayCount = 0;
        for (HijriDayCell cell : month.getDays()) {
            if (cell.isToday()) {
                todayCount++;
                Assert.assertEquals(15, cell.getHijriDay());
            }
            if (cell.isFriday()) {
                fridayCount++;
                Assert.assertEquals(Calendar.FRIDAY, cell.getDayOfWeek());
            }
        }
        Assert.assertEquals(1, todayCount);
        Assert.assertTrue("Every month has at least 4 Fridays", fridayCount >= 4 && fridayCount <= 5);
    }

    @Test
    public void currentHijriDate_appliesPositiveAndNegativeOffsets() {
        GregorianCalendar base = new GregorianCalendar(2026, Calendar.MARCH, 1);
        int[] zero = HijriCalendarService.currentHijriDate(base.getTime(), 0);
        int[] plusOne = HijriCalendarService.currentHijriDate(base.getTime(), 1);
        int[] minusOne = HijriCalendarService.currentHijriDate(base.getTime(), -1);

        Assert.assertEquals(3, zero.length);
        Assert.assertFalse(zero[0] == plusOne[0] && zero[1] == plusOne[1] && zero[2] == plusOne[2]);
        Assert.assertFalse(zero[0] == minusOne[0] && zero[1] == minusOne[1] && zero[2] == minusOne[2]);
    }

    @Test
    public void formattingHelpers_returnNonEmptyLocalizedStrings() {
        HijriMonth month = HijriCalendarService.buildMonth(1447, 8, 1447, 8, 1);
        Assert.assertFalse(HijriCalendarService.formatHijriMonthYear(1447, 8, "ar").isEmpty());
        Assert.assertFalse(HijriCalendarService.formatHijriMonthYear(1447, 8, "en").isEmpty());
        Assert.assertFalse(HijriCalendarService.formatGregorianSpan(month, "ar").isEmpty());
        Assert.assertFalse(HijriCalendarService.formatGregorianSpan(month, "en").isEmpty());
        Assert.assertEquals(7, HijriCalendarService.weekdayShortNames("ar").length);
        Assert.assertEquals(7, HijriCalendarService.weekdayShortNames("en").length);
    }

    @Test
    public void weekdayIndex_alignsFirstDayOfMonthWithLeadingEmptyCells() {
        HijriMonth month = HijriCalendarService.buildMonth(1447, 8, 1447, 8, 1);
        int firstDow = month.getDays().get(0).getDayOfWeek();
        Assert.assertEquals(HijriCalendarService.weekdayIndex(firstDow), month.getLeadingEmptyCells());
        Assert.assertEquals(0, HijriCalendarService.weekdayIndex(Calendar.SATURDAY));
        Assert.assertEquals(6, HijriCalendarService.weekdayIndex(Calendar.FRIDAY));
    }
}
