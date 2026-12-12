package com.bayoumi.util.location;

import java.util.OptionalDouble;
import java.util.regex.Pattern;

public class CoordinatesValidator {

    public static final double MIN_LATITUDE = -90.0;
    public static final double MAX_LATITUDE = 90.0;
    public static final double MIN_LONGITUDE = -180.0;
    public static final double MAX_LONGITUDE = 180.0;
    private static final Pattern DECIMAL_PATTERN = Pattern.compile("^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)$");

    private CoordinatesValidator() {
    }

    /**
     * Cases: null, blank, non-numeric, float/hex literals, NaN/Infinity, < -90, > 90, exact boundaries, valid decimal.
     */
    public static OptionalDouble parseLatitude(String rawValue) {
        return parseBoundedCoordinate(rawValue, MIN_LATITUDE, MAX_LATITUDE);
    }

    /**
     * Cases: null, blank, non-numeric, float/hex literals, NaN/Infinity, < -180, > 180, exact boundaries, valid decimal.
     */
    public static OptionalDouble parseLongitude(String rawValue) {
        return parseBoundedCoordinate(rawValue, MIN_LONGITUDE, MAX_LONGITUDE);
    }

    private static OptionalDouble parseBoundedCoordinate(String rawValue, double min, double max) {
        if (rawValue == null) {
            return OptionalDouble.empty();
        }
        String trimmed = rawValue.trim();
        if (trimmed.isEmpty() || !DECIMAL_PATTERN.matcher(trimmed).matches()) {
            return OptionalDouble.empty();
        }
        try {
            double parsed = Double.parseDouble(trimmed);
            if (!Double.isFinite(parsed) || parsed < min || parsed > max) {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(parsed == 0.0 ? 0.0 : parsed);
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
    }
}
