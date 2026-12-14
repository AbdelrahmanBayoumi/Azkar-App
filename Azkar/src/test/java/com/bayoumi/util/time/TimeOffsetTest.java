package com.bayoumi.util.time;

import com.bayoumi.models.settings.Settings;
import com.bayoumi.storage.preferences.PreferencesType;
import org.junit.Assert;
import org.junit.Test;

import java.util.Calendar;
import java.util.Date;

public class TimeOffsetTest {

    @Test
    public void addMinutesToJavaUtilDate_addsPositiveAndNegativeMinutes() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.JANUARY, 15, 23, 50, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date base = cal.getTime();

        Date plusTwenty = Utilities.addMinutesToJavaUtilDate(base, 20);
        Assert.assertEquals(base.getTime() + 20L * 60_000L, plusTwenty.getTime());

        Date minusThirty = Utilities.addMinutesToJavaUtilDate(base, -30);
        Assert.assertEquals(base.getTime() - 30L * 60_000L, minusThirty.getTime());

        Date zero = Utilities.addMinutesToJavaUtilDate(base, 0);
        Assert.assertEquals(base.getTime(), zero.getTime());
    }

    @Test
    public void clampTimeOffsetMinutes_clampsToAllowedRange() {
        Assert.assertEquals(Settings.MIN_TIME_OFFSET_MINUTES, Settings.clampTimeOffsetMinutes(-500));
        Assert.assertEquals(Settings.MAX_TIME_OFFSET_MINUTES, Settings.clampTimeOffsetMinutes(500));
        Assert.assertEquals(0, Settings.clampTimeOffsetMinutes(0));
        Assert.assertEquals(-15, Settings.clampTimeOffsetMinutes(-15));
        Assert.assertEquals(45, Settings.clampTimeOffsetMinutes(45));
    }

    @Test
    public void timeOffsetPreference_defaultsToZero() {
        Assert.assertEquals("time_offset_minutes", PreferencesType.TIME_OFFSET_MINUTES.getName());
        Assert.assertEquals("0", PreferencesType.TIME_OFFSET_MINUTES.getDefaultValue());
    }
}
