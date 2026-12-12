package com.bayoumi.util.prayertimes;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.CalculationParameters;
import com.bayoumi.models.settings.PrayerTimeSettings;
import com.bayoumi.util.Utility;

import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

public class CalculationMethodInfoUtil {

    private CalculationMethodInfoUtil() {
    }

    /**
     * Cases: null method, unknown method enum value, angle-based Isha, interval-based Isha (e.g. Umm al-Qura).
     */
    public static String formatMethodDescription(PrayerTimeSettings.Method method, ResourceBundle bundle) {
        Objects.requireNonNull(bundle, "bundle must not be null");
        if (method == null || method.getValue() == null || method.getValue().trim().isEmpty()) {
            return Utility.toUTF(bundle.getString("prayerMethodInfo.unavailable"));
        }
        try {
            CalculationParameters params = CalculationMethod.valueOf(method.getValue().trim()).getParameters();
            boolean isRtl = "RIGHT_TO_LEFT".equals(Utility.toUTF(bundle.getString("dir")));
            String rawName = isRtl ? method.getArabicName() : method.getEnglishName();
            String methodName = rawName == null ? "" : rawName;
            String fajrAngle = formatAngle(params.fajrAngle);

            if (params.ishaInterval > 0) {
                return String.format(
                        Locale.ROOT,
                        Utility.toUTF(bundle.getString("prayerMethodInfo.intervalTemplate")),
                        methodName,
                        fajrAngle,
                        params.ishaInterval
                );
            }
            return String.format(
                    Locale.ROOT,
                    Utility.toUTF(bundle.getString("prayerMethodInfo.angleTemplate")),
                    methodName,
                    fajrAngle,
                    formatAngle(params.ishaAngle)
            );
        } catch (IllegalArgumentException ex) {
            return Utility.toUTF(bundle.getString("prayerMethodInfo.unavailable"));
        }
    }

    private static String formatAngle(double angle) {
        if (angle == Math.rint(angle)) {
            return String.valueOf((long) angle);
        }
        return String.valueOf(angle);
    }
}
