package com.bayoumi.controllers.settings.azkar;

import javafx.geometry.Pos;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NotificationPreviewSelectionTest {

    @Test
    public void triggersPreviewOnlyWhenSelectedPositionIsNonNullAndChanged() {
        assertFalse(AzkarSettingsController.hasPositionChanged(Pos.BOTTOM_RIGHT, null));
        assertFalse(AzkarSettingsController.hasPositionChanged(Pos.BOTTOM_RIGHT, Pos.BOTTOM_RIGHT));
        assertTrue(AzkarSettingsController.hasPositionChanged(Pos.BOTTOM_RIGHT, Pos.TOP_RIGHT));
        assertTrue(AzkarSettingsController.hasPositionChanged(null, Pos.CENTER));
    }

    @Test
    public void selectsFallbackTextWhenAzkarListIsEmptyOrNull() {
        Random random = new Random(7);
        assertEquals("fallback", AzkarSettingsController.selectPreviewText(Collections.emptyList(), "fallback", random));
        assertEquals("fallback", AzkarSettingsController.selectPreviewText(null, "fallback", random));
    }

    @Test
    public void selectsZekrFromNonEmptyList() {
        List<String> azkar = Arrays.asList("سبحان الله", "الحمد لله", "الله أكبر");
        String picked = AzkarSettingsController.selectPreviewText(azkar, "fallback", new Random(7));
        assertTrue(azkar.contains(picked));
    }
}
