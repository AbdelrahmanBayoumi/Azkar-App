package com.bayoumi.models.settings;

import javafx.geometry.Pos;
import org.junit.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class NotificationPositionTest {

    @Test
    public void parsesLegacyPosValuesAndRandomAndFallsBackOnInvalidInput() {
        assertEquals(NotificationPosition.TOP_RIGHT, NotificationPosition.fromPreference("TOP_RIGHT"));
        assertEquals(NotificationPosition.BOTTOM_RIGHT, NotificationPosition.fromPreference("BOTTOM_RIGHT"));
        assertEquals(NotificationPosition.TOP_LEFT, NotificationPosition.fromPreference("TOP_LEFT"));
        assertEquals(NotificationPosition.BOTTOM_LEFT, NotificationPosition.fromPreference("BOTTOM_LEFT"));
        assertEquals(NotificationPosition.CENTER, NotificationPosition.fromPreference("CENTER"));
        assertEquals(NotificationPosition.RANDOM, NotificationPosition.fromPreference("RANDOM"));
        assertEquals(NotificationPosition.RANDOM, NotificationPosition.fromPreference(" random "));
        assertEquals(NotificationPosition.BOTTOM_RIGHT, NotificationPosition.fromPreference(null));
        assertEquals(NotificationPosition.BOTTOM_RIGHT, NotificationPosition.fromPreference(""));
        assertEquals(NotificationPosition.BOTTOM_RIGHT, NotificationPosition.fromPreference("UNKNOWN_POS"));
    }

    @Test
    public void fixedPositionsResolveToTheirExactJavaFxPos() {
        Random random = new Random(42);
        assertEquals(Pos.TOP_RIGHT, NotificationPosition.TOP_RIGHT.resolvePosition(random));
        assertEquals(Pos.BOTTOM_RIGHT, NotificationPosition.BOTTOM_RIGHT.resolvePosition(random));
        assertEquals(Pos.TOP_LEFT, NotificationPosition.TOP_LEFT.resolvePosition(random));
        assertEquals(Pos.BOTTOM_LEFT, NotificationPosition.BOTTOM_LEFT.resolvePosition(random));
        assertEquals(Pos.CENTER, NotificationPosition.CENTER.resolvePosition(random));
    }

    @Test
    public void randomPositionResolvesOnlyToValidFixedPositions() {
        Set<Pos> allowed = EnumSet.copyOf(Arrays.asList(
                Pos.TOP_RIGHT, Pos.BOTTOM_RIGHT, Pos.TOP_LEFT, Pos.BOTTOM_LEFT, Pos.CENTER
        ));
        Set<Pos> observed = EnumSet.noneOf(Pos.class);
        Random random = new Random(12345);
        for (int i = 0; i < 100; i++) {
            Pos resolved = NotificationPosition.RANDOM.resolvePosition(random);
            assertNotNull(resolved);
            assertTrue(allowed.contains(resolved));
            observed.add(resolved);
        }
        assertEquals(allowed.size(), observed.size());
        assertNotNull(NotificationPosition.RANDOM.resolvePosition(null));
    }

    @Test
    public void convertsAllPositionsToLocalizedArabicAndEnglishLabels() {
        assertEquals("عشوائي", NotificationSettings.posArabicConverter().toString(NotificationPosition.RANDOM));
        assertEquals("Random", NotificationSettings.posEnglishConverter().toString(NotificationPosition.RANDOM));
        assertEquals("", NotificationSettings.posArabicConverter().toString(null));
        assertEquals("", NotificationSettings.posEnglishConverter().toString(null));
    }
}
