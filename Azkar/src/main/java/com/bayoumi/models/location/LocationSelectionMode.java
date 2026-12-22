package com.bayoumi.models.location;

import java.util.Locale;

public enum LocationSelectionMode {
    AUTO,
    ONLINE_SEARCH,
    CITY_LIST,
    COORDINATES;

    public static LocationSelectionMode fromPreference(String rawValue, boolean isManualLocationSelected) {
        if (rawValue != null) {
            String normalized = rawValue.trim().toUpperCase(Locale.US);
            if ("MANUAL".equals(normalized)) {
                return CITY_LIST;
            }
            if (!normalized.isEmpty() && !"UNSET".equals(normalized)) {
                for (LocationSelectionMode mode : values()) {
                    if (mode.name().equals(normalized)) {
                        return mode;
                    }
                }
            }
        }
        return isManualLocationSelected ? CITY_LIST : AUTO;
    }

    public boolean isManualFlag() {
        return this != AUTO;
    }
}
