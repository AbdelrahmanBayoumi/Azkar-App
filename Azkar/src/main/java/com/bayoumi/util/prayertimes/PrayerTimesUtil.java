package com.bayoumi.util.prayertimes;

import com.batoulapps.adhan.*;
import com.batoulapps.adhan.data.DateComponents;
import com.bayoumi.models.settings.PrayerTimeSettings;

import java.util.Date;

public class PrayerTimesUtil {

    public static PrayerTimes getPrayerTimesToday(PrayerTimeSettings prayerTimeSettings, Date nowDate) {
        return calculate(
                prayerTimeSettings.getLatitude(),
                prayerTimeSettings.getLongitude(),
                prayerTimeSettings.getMethod().getValue(),
                prayerTimeSettings.getAsrJuristic(),
                prayerTimeSettings.isSummerTiming(),
                new int[]{
                        prayerTimeSettings.getFajrAdjustment(),
                        prayerTimeSettings.getSunriseAdjustment(),
                        prayerTimeSettings.getDhuhrAdjustment(),
                        prayerTimeSettings.getAsrAdjustment(),
                        prayerTimeSettings.getMaghribAdjustment(),
                        prayerTimeSettings.getIshaAdjustment()
                },
                nowDate);
    }

    static PrayerTimes calculate(double latitude, double longitude, String methodValue, int asrJuristic,
                                 boolean summerTiming, int[] adjustments, Date nowDate) {
        final Coordinates coordinates = new Coordinates(latitude, longitude);
        final DateComponents dateComponents = DateComponents.from(nowDate);
        final CalculationParameters parameters = CalculationMethod.valueOf(methodValue).getParameters();
        parameters.madhab = asrJuristic == 0 ? Madhab.SHAFI : Madhab.HANAFI;

        // Adjustments
        parameters.adjustments.fajr = adjustments[0];
        parameters.adjustments.sunrise = adjustments[1];
        parameters.adjustments.dhuhr = adjustments[2];
        parameters.adjustments.asr = adjustments[3];
        parameters.adjustments.maghrib = adjustments[4];
        parameters.adjustments.isha = adjustments[5];

        PrayerTimes prayerTimes = new PrayerTimes(coordinates, dateComponents, parameters);
        if (summerTiming) {
            prayerTimes.fajr.setTime(prayerTimes.fajr.getTime() + 60 * 60 * 1000);
            prayerTimes.sunrise.setTime(prayerTimes.sunrise.getTime() + 60 * 60 * 1000);
            prayerTimes.dhuhr.setTime(prayerTimes.dhuhr.getTime() + 60 * 60 * 1000);
            prayerTimes.asr.setTime(prayerTimes.asr.getTime() + 60 * 60 * 1000);
            prayerTimes.maghrib.setTime(prayerTimes.maghrib.getTime() + 60 * 60 * 1000);
            prayerTimes.isha.setTime(prayerTimes.isha.getTime() + 60 * 60 * 1000);
        }


        return prayerTimes;
    }
}
