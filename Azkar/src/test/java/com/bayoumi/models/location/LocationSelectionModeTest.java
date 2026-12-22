package com.bayoumi.models.location;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocationSelectionModeTest {

    @Test
    public void fromPreference_parsesAllValidModesCaseInsensitively() {
        assertEquals(LocationSelectionMode.AUTO, LocationSelectionMode.fromPreference("AUTO", true));
        assertEquals(LocationSelectionMode.AUTO, LocationSelectionMode.fromPreference(" auto ", true));
        assertEquals(LocationSelectionMode.ONLINE_SEARCH, LocationSelectionMode.fromPreference("online_search", false));
        assertEquals(LocationSelectionMode.CITY_LIST, LocationSelectionMode.fromPreference("CITY_LIST", false));
        assertEquals(LocationSelectionMode.CITY_LIST, LocationSelectionMode.fromPreference("MANUAL", false));
        assertEquals(LocationSelectionMode.COORDINATES, LocationSelectionMode.fromPreference("coordinates", false));
    }

    @Test
    public void fromPreference_fallsBackToLegacyBooleanFlag() {
        assertEquals(LocationSelectionMode.CITY_LIST, LocationSelectionMode.fromPreference(null, true));
        assertEquals(LocationSelectionMode.AUTO, LocationSelectionMode.fromPreference(null, false));
        assertEquals(LocationSelectionMode.CITY_LIST, LocationSelectionMode.fromPreference("", true));
        assertEquals(LocationSelectionMode.AUTO, LocationSelectionMode.fromPreference("UNSET", false));
        assertEquals(LocationSelectionMode.CITY_LIST, LocationSelectionMode.fromPreference("UNKNOWN_MODE", true));
        assertEquals(LocationSelectionMode.AUTO, LocationSelectionMode.fromPreference("UNKNOWN_MODE", false));
    }

    @Test
    public void isManualFlag_returnsFalseOnlyForAuto() {
        assertFalse(LocationSelectionMode.AUTO.isManualFlag());
        assertTrue(LocationSelectionMode.ONLINE_SEARCH.isManualFlag());
        assertTrue(LocationSelectionMode.CITY_LIST.isManualFlag());
        assertTrue(LocationSelectionMode.COORDINATES.isManualFlag());
    }
}
