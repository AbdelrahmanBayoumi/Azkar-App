package com.bayoumi.util.time;

import com.bayoumi.models.settings.AzkarSettings;
import org.junit.Test;

import java.util.Locale;
import java.util.ResourceBundle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class SecondsDurationTest {

    @Test
    public void clampsDurationWithinOneToSixtySeconds() {
        assertEquals(1, AzkarSettings.clampAzkarDuration(-5));
        assertEquals(1, AzkarSettings.clampAzkarDuration(0));
        assertEquals(1, AzkarSettings.clampAzkarDuration(1));
        assertEquals(10, AzkarSettings.clampAzkarDuration(10));
        assertEquals(60, AzkarSettings.clampAzkarDuration(60));
        assertEquals(60, AzkarSettings.clampAzkarDuration(120));
    }

    @Test
    public void formatsSecondsPluralityInArabicAndEnglish() {
        ResourceBundle arBundle = ResourceBundle.getBundle("bundles.language", new Locale("ar"));
        ResourceBundle enBundle = ResourceBundle.getBundle("bundles.language", new Locale("en"));

        assertEquals("second", ArabicNumeralDiscrimination.secondsArabicPlurality(enBundle, 1));
        assertEquals("seconds", ArabicNumeralDiscrimination.secondsArabicPlurality(enBundle, 2));
        assertEquals("seconds", ArabicNumeralDiscrimination.secondsArabicPlurality(enBundle, 15));

        String arOne = ArabicNumeralDiscrimination.secondsArabicPlurality(arBundle, 1);
        String arTwo = ArabicNumeralDiscrimination.secondsArabicPlurality(arBundle, 2);
        String arFive = ArabicNumeralDiscrimination.secondsArabicPlurality(arBundle, 5);
        String arFifteen = ArabicNumeralDiscrimination.secondsArabicPlurality(arBundle, 15);

        assertFalse(arOne.isEmpty());
        assertFalse(arTwo.isEmpty());
        assertFalse(arFive.isEmpty());
        assertEquals(arOne, arFifteen);
        assertFalse(arOne.equals(arTwo));
        assertFalse(arOne.equals(arFive));
    }
}
