package com.bayoumi.storage.preferences;

import com.bayoumi.storage.KeyValueStore;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class Preferences extends KeyValueStore<PreferencesType> {
    private static Preferences instance;

    public static synchronized Preferences getInstance() {
        if (instance == null) {
            instance = new Preferences();
        }
        return instance;
    }

    public static synchronized void init() {
        if (instance == null) {
            instance = new Preferences();
        }
    }

    private Preferences() {
        super("preferences", PreferencesType.class);
    }

    @Override
    protected List<PreferencesType> getKeysAllowedToHaveEmptyValues() {
        return Arrays.asList(
                PreferencesType.ADHAN_AUDIO,
                PreferencesType.AUDIO_NAME,
                PreferencesType.COUNTRY,
                PreferencesType.SKIPPED_UPDATE_VERSION
        );
    }


    private static final String PREFERENCES_PREFIX = "preferences.";

    public Map<String, String> getAllWithPrefix() {
        return stripSensitiveKeys(super.getAll(PREFERENCES_PREFIX));
    }

    public Map<String, String> getAllWithPrefixOrThrow() throws SQLException {
        return stripSensitiveKeys(super.getAllOrThrow(PREFERENCES_PREFIX));
    }

    private static Map<String, String> stripSensitiveKeys(Map<String, String> prefs) {
        prefs.remove(PREFERENCES_PREFIX + PreferencesType.LATITUDE.getName());
        prefs.remove(PREFERENCES_PREFIX + PreferencesType.LONGITUDE.getName());
        return prefs;
    }
}
