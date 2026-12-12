package com.bayoumi.models.settings;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NotificationSizeTest {

    @Test
    public void parsesAllLevelsCaseInsensitivelyAndFallsBackToMedium() {
        assertEquals(NotificationSize.XS, NotificationSize.fromPreference("XS"));
        assertEquals(NotificationSize.S, NotificationSize.fromPreference("s"));
        assertEquals(NotificationSize.M, NotificationSize.fromPreference("M"));
        assertEquals(NotificationSize.L, NotificationSize.fromPreference("L"));
        assertEquals(NotificationSize.XL, NotificationSize.fromPreference(" xl "));
        assertEquals(NotificationSize.M, NotificationSize.fromPreference(null));
        assertEquals(NotificationSize.M, NotificationSize.fromPreference(""));
        assertEquals(NotificationSize.M, NotificationSize.fromPreference("UNKNOWN"));
    }

    @Test
    public void scalesFontAndBoxDimensionsMonotonicallyFromXsToXl() {
        NotificationSize[] ordered = {
                NotificationSize.XS,
                NotificationSize.S,
                NotificationSize.M,
                NotificationSize.L,
                NotificationSize.XL
        };
        for (int i = 1; i < ordered.length; i++) {
            assertTrue(ordered[i].getFontSize() > ordered[i - 1].getFontSize());
            assertTrue(ordered[i].getMinWidth() > ordered[i - 1].getMinWidth());
            assertTrue(ordered[i].getMaxWidth() > ordered[i - 1].getMaxWidth());
            assertTrue(ordered[i].getTextMaxWidth() > ordered[i - 1].getTextMaxWidth());
        }
    }
}
