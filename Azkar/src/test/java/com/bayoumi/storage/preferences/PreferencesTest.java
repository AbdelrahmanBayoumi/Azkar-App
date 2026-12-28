package com.bayoumi.storage.preferences;

import com.bayoumi.storage.DatabaseManager;
import org.junit.Test;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.DriverManager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PreferencesTest {

    @Test
    public void countryPreferenceAllowsEmptyValueWithoutRevertingToDefault() throws Exception {
        DatabaseManager databaseManager = DatabaseManager.getInstance();
        Connection previousConnection = databaseManager.con;
        Field instanceField = Preferences.class.getDeclaredField("instance");
        instanceField.setAccessible(true);
        Object previousInstance = instanceField.get(null);

        try (Connection memoryConnection = DriverManager.getConnection("jdbc:sqlite::memory:")) {
            databaseManager.con = memoryConnection;
            instanceField.set(null, null);

            Preferences.init();
            Preferences preferences = Preferences.getInstance();

            assertTrue(preferences.getKeysAllowedToHaveEmptyValues().contains(PreferencesType.COUNTRY));
            assertEquals("Egypt", preferences.get(PreferencesType.COUNTRY));

            preferences.set(PreferencesType.COUNTRY, "");
            assertEquals("", preferences.get(PreferencesType.COUNTRY));

            preferences.set(PreferencesType.CITY, "");
            assertEquals("Cairo", preferences.get(PreferencesType.CITY));

            preferences.set(PreferencesType.LATITUDE, "30.0444");
            preferences.set(PreferencesType.LONGITUDE, "31.2357");
            assertEquals("30.0444", preferences.get(PreferencesType.LATITUDE));
            assertEquals("31.2357", preferences.get(PreferencesType.LONGITUDE));

            assertFalse(preferences.getAllWithPrefix().containsKey("preferences.latitude"));
            assertFalse(preferences.getAllWithPrefix().containsKey("preferences.longitude"));
            assertFalse(preferences.getAllWithPrefixOrThrow().containsKey("preferences.latitude"));
            assertFalse(preferences.getAllWithPrefixOrThrow().containsKey("preferences.longitude"));
            assertTrue(preferences.getAllWithPrefix().containsKey("preferences.city"));
        } finally {
            databaseManager.con = previousConnection;
            instanceField.set(null, previousInstance);
        }
    }
}
