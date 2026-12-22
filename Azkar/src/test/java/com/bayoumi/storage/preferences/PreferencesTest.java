package com.bayoumi.storage.preferences;

import com.bayoumi.storage.DatabaseManager;
import org.junit.Test;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.DriverManager;

import static org.junit.Assert.assertEquals;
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

            assertTrue(preferences.getKeysThatDoNotAllowedToHaveEmptyValues().contains(PreferencesType.COUNTRY));
            assertEquals("Egypt", preferences.get(PreferencesType.COUNTRY));

            preferences.set(PreferencesType.COUNTRY, "");
            assertEquals("", preferences.get(PreferencesType.COUNTRY));

            preferences.set(PreferencesType.CITY, "");
            assertEquals("Cairo", preferences.get(PreferencesType.CITY));
        } finally {
            databaseManager.con = previousConnection;
            instanceField.set(null, previousInstance);
        }
    }
}
