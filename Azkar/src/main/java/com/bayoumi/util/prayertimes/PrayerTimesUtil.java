package com.bayoumi.util.prayertimes;

import com.batoulapps.adhan.*;
import com.batoulapps.adhan.data.DateComponents;
import com.bayoumi.models.settings.PrayerTimeSettings;

import java.util.Calendar;
import java.util.Date;

public class PrayerTimesUtil {

    public static PrayerTimes getPrayerTimesToday(PrayerTimeSettings prayerTimeSettings, Date nowDate) {
        final Coordinates coordinates = new Coordinates(prayerTimeSettings.getLatitude(), prayerTimeSettings.getLongitude());
        final DateComponents dateComponents = DateComponents.from(nowDate);
        final CalculationParameters parameters = buildBaseParameters(prayerTimeSettings);

        // Adjustments
        parameters.adjustments.fajr = prayerTimeSettings.getFajrAdjustment();
        parameters.adjustments.sunrise = prayerTimeSettings.getSunriseAdjustment();
        parameters.adjustments.dhuhr = prayerTimeSettings.getDhuhrAdjustment();
        parameters.adjustments.asr = prayerTimeSettings.getAsrAdjustment();
        parameters.adjustments.maghrib = prayerTimeSettings.getMaghribAdjustment();
        parameters.adjustments.isha = prayerTimeSettings.getIshaAdjustment();

        PrayerTimes prayerTimes = new PrayerTimes(coordinates, dateComponents, parameters);
        if (prayerTimeSettings.isSummerTiming()) {
            addOneHourIfPresent(prayerTimes.fajr);
            addOneHourIfPresent(prayerTimes.sunrise);
            addOneHourIfPresent(prayerTimes.dhuhr);
            addOneHourIfPresent(prayerTimes.asr);
            addOneHourIfPresent(prayerTimes.maghrib);
            addOneHourIfPresent(prayerTimes.isha);
        }

        return prayerTimes;
    }

    public static boolean areCoordinatesSupported(PrayerTimeSettings prayerTimeSettings,
                                                  double latitude,
                                                  double longitude,
                                                  Date nowDate) {
        final CalculationParameters parameters = buildBaseParameters(prayerTimeSettings);
        final Coordinates coordinates = new Coordinates(latitude, longitude);

        final Calendar calendar = Calendar.getInstance();
        calendar.setTime(nowDate);
        final int year = calendar.get(Calendar.YEAR);

        // Polar circle locations can pass near an equinox yet lack sunrise/sunset at a solstice.
        final DateComponents[] checkDates = new DateComponents[]{
                DateComponents.from(nowDate),
                new DateComponents(year, 6, 21),
                new DateComponents(year, 12, 21)
        };
        for (DateComponents dateComponents : checkDates) {
            if (!hasAllPrayerTimes(new PrayerTimes(coordinates, dateComponents, parameters))) {
                return false;
            }
        }
        return true;
    }

    private static CalculationParameters buildBaseParameters(PrayerTimeSettings prayerTimeSettings) {
        final CalculationParameters parameters = resolveMethod(prayerTimeSettings).getParameters();
        parameters.madhab = prayerTimeSettings.getAsrJuristic() == 0 ? Madhab.SHAFI : Madhab.HANAFI;
        return parameters;
    }

    private static CalculationMethod resolveMethod(PrayerTimeSettings prayerTimeSettings) {
        if (prayerTimeSettings.getMethod() != null && prayerTimeSettings.getMethod().getValue() != null) {
            return CalculationMethod.valueOf(prayerTimeSettings.getMethod().getValue());
        }
        return CalculationMethod.MUSLIM_WORLD_LEAGUE;
    }

    private static boolean hasAllPrayerTimes(PrayerTimes prayerTimes) {
        return prayerTimes.fajr != null
                && prayerTimes.sunrise != null
                && prayerTimes.dhuhr != null
                && prayerTimes.asr != null
                && prayerTimes.maghrib != null
                && prayerTimes.isha != null;
    }

    private static void addOneHourIfPresent(Date date) {
        if (date != null) {
            date.setTime(date.getTime() + 60L * 60L * 1000L);
        }
    }
}