package com.bayoumi.util.location;

import java.util.OptionalDouble;

public class CoordinatesValidator {

    public static final double MIN_LATITUDE = -90.0;
    public static final double MAX_LATITUDE = 90.0;
    public static final double MIN_LONGITUDE = -180.0;
    public static final double MAX_LONGITUDE = 180.0;

    private CoordinatesValidator() {
    }

    /**
     * Cases: null, blank, non-numeric, NaN/Infinity, < -90, > 90, exact boundaries -90/90, valid decimal.
     */
    public static OptionalDouble parseLatitude(String rawValue) {
        return parseBoundedCoordinate(rawValue, MIN_LATITUDE, MAX_LATITUDE);
    }

    /**
     * Cases: null, blank, non-numeric, NaN/Infinity, < -180, > 180, exact boundaries -180/180, valid decimal.
     */
    public static OptionalDouble parseLongitude(String rawValue) {
        return parseBoundedCoordinate(rawValue, MIN_LONGITUDE, MAX_LONGITUDE);
    }

    private static OptionalDouble parseBoundedCoordinate(String rawValue, double min, double max) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return OptionalDouble.empty();
        }
        try {
            double parsed = Double.parseDouble(rawValue.trim());
            if (!Double.isFinite(parsed) || parsed < min || parsed > max) {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(parsed);
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
    }
}
