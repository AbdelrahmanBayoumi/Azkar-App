package com.bayoumi.controllers.settings.azkar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AzkarSettingsSpinnerParseTest {

    @Test
    public void parseSpinnerText_parsesValidIntegers() {
        assertEquals(15, AzkarSettingsController.parseSpinnerText("15", 5));
        assertEquals(42, AzkarSettingsController.parseSpinnerText("  42  ", 5));
        assertEquals(0, AzkarSettingsController.parseSpinnerText("0", 5));
    }

    @Test
    public void parseSpinnerText_returnsFallbackOnInvalidOrOverflow() {
        assertEquals(7, AzkarSettingsController.parseSpinnerText(null, 7));
        assertEquals(7, AzkarSettingsController.parseSpinnerText("", 7));
        assertEquals(7, AzkarSettingsController.parseSpinnerText("   ", 7));
        assertEquals(7, AzkarSettingsController.parseSpinnerText("abc", 7));
        assertEquals(7, AzkarSettingsController.parseSpinnerText("12000000000", 7));
    }
}
