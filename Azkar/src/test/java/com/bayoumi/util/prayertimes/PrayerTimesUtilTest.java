package com.bayoumi.util.prayertimes;

import com.batoulapps.adhan.PrayerTimes;
import com.bayoumi.models.settings.PrayerTimeSettings;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Calendar;
import java.util.Date;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class PrayerTimesUtilTest {

    private PrayerTimeSettings buildSettings(double lat, double lon, boolean summerTiming) throws Exception {
        // Allocate without running loadSettings() so test stays independent of SQLite
        sun.misc.Unsafe unsafe = getUnsafe();
        PrayerTimeSettings settings = (PrayerTimeSettings) unsafe.allocateInstance(PrayerTimeSettings.class);
        setField(settings, "latitude", lat);
        setField(settings, "longitude", lon);
        setField(settings, "summerTiming", summerTiming);
        setField(settings, "asrJuristic", 0);
        setField(settings, "method", new PrayerTimeSettings.Method(5, "مصر", "Egyptian", "EGYPTIAN"));
        return settings;
    }

    private static sun.misc.Unsafe getUnsafe() throws Exception {
        Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (sun.misc.Unsafe) field.get(null);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Test
    public void getPrayerTimesToday_handlesPolarCoordinatesWithSummerTiming() throws Exception {
        PrayerTimeSettings polarSettings = buildSettings(90.0, 0.0, true);
        PrayerTimes times = PrayerTimesUtil.getPrayerTimesToday(polarSettings, new Date());
        assertNotNull(times);
        assertFalse(PrayerTimesUtil.areCoordinatesSupported(polarSettings, 90.0, 0.0, new Date()));
    }

    @Test
    public void areCoordinatesSupported_returnsTrueForCairo() throws Exception {
        PrayerTimeSettings settings = buildSettings(30.0444, 31.2357, false);
        assertTrue(PrayerTimesUtil.areCoordinatesSupported(settings, 30.0444, 31.2357, new Date()));
    }

    @Test
    public void areCoordinatesSupported_rejectsArcticLocationEvenOnEquinox() throws Exception {
        Calendar equinox = Calendar.getInstance();
        equinox.set(2026, Calendar.MARCH, 21, 12, 0, 0);
        // Tromso, Norway passes on equinox but has polar day/night at solstices
        PrayerTimeSettings settings = buildSettings(69.6492, 18.9553, false);
        assertFalse(PrayerTimesUtil.areCoordinatesSupported(settings, 69.6492, 18.9553, equinox.getTime()));
    }
}
