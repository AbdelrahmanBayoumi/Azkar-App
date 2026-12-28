package com.bayoumi.util.prayertimes;

import com.bayoumi.models.settings.PrayerTimeSettings;
import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertTrue;

public class CalculationMethodInfoUtilTest {

    @Test
    public void formatsAngleBasedMethodInArabicAndEnglish() {
        ResourceBundle arBundle = ResourceBundle.getBundle("bundles.language", new Locale("ar"));
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));
        PrayerTimeSettings.Method egyptian = new PrayerTimeSettings.Method(
                5,
                "الهيئة المصرية العامة للمساحة",
                "Egyptian General Authority of Survey",
                "EGYPTIAN"
        );

        String arInfo = CalculationMethodInfoUtil.formatMethodDescription(egyptian, arBundle);
        String enInfo = CalculationMethodInfoUtil.formatMethodDescription(egyptian, enBundle);

        assertTrue(arInfo.contains("19.5 درجة"));
        assertTrue(arInfo.contains("17.5 درجة"));
        assertTrue(enInfo.contains("Egyptian General Authority of Survey"));
        assertTrue(enInfo.contains("19.5°"));
        assertTrue(enInfo.contains("17.5°"));
    }

    @Test
    public void formatsIntervalBasedMethodSuchAsUmmAlQura() {
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));
        PrayerTimeSettings.Method ummAlQura = new PrayerTimeSettings.Method(
                4,
                "أم القرى",
                "Umm Al-Qura University, Makkah",
                "UMM_AL_QURA"
        );

        String info = CalculationMethodInfoUtil.formatMethodDescription(ummAlQura, enBundle);
        assertTrue(info.contains("18.5°"));
        assertTrue(info.contains("90 min"));
    }

    @Test
    public void returnsUnavailableFallbackForNullOrUnknownMethod() {
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));

        String nullInfo = CalculationMethodInfoUtil.formatMethodDescription(null, enBundle);
        String unknownInfo = CalculationMethodInfoUtil.formatMethodDescription(
                new PrayerTimeSettings.Method(99, "غير معروف", "Unknown", "INVALID_METHOD"),
                enBundle
        );

        assertTrue(nullInfo.contains("unavailable"));
        assertTrue(unknownInfo.contains("unavailable"));
    }
}
