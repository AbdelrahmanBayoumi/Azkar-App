package com.bayoumi.util.location;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

public class CoordinatesValidator {

    public static final double MIN_LATITUDE = -90.0;
    public static final double MAX_LATITUDE = 90.0;
    public static final double MIN_LONGITUDE = -180.0;
    public static final double MAX_LONGITUDE = 180.0;
    private static final Pattern DECIMAL_PATTERN = Pattern.compile("^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)$");
    private static final Pattern PAIR_SPLIT_SEPARATOR = Pattern.compile("\\s*[،;]\\s*|\\s*,\\s+|\\s+,\\s*|\\s+");
    private static final Pattern COMMA_SPLIT_WITH_DOT = Pattern.compile("\\s*,\\s*");
    private static final Pattern ARABIC_OR_SEMICOLON_SPLIT = Pattern.compile("\\s*[،;]\\s*");
    private static final Pattern WHITESPACE_SPLIT = Pattern.compile("\\s+");

    private CoordinatesValidator() {
    }

    public static OptionalDouble parseLatitude(String rawValue) {
        return parseBoundedCoordinate(rawValue, MIN_LATITUDE, MAX_LATITUDE);
    }

    public static OptionalDouble parseLongitude(String rawValue) {
        return parseBoundedCoordinate(rawValue, MIN_LONGITUDE, MAX_LONGITUDE);
    }

    public static String formatCoordinate(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Coordinate must be finite: " + value);
        }
        return BigDecimal.valueOf(value == 0.0 ? 0.0 : value).stripTrailingZeros().toPlainString();
    }

    /**
     * Parses a pasted coordinate pair such as "31.2001, 29.9187", "31.2001,29.9187",
     * "(30.0444, 31.2357)", "31.2001، 29.9187", or "31.2001 29.9187".
     * Avoids splitting a single decimal-comma value like "30,05".
     */
    public static Optional<double[]> parseCoordinatePair(String rawValue) {
        if (rawValue == null) {
            return Optional.empty();
        }
        String normalized = normalizeBase(rawValue);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        if ((normalized.startsWith("(") && normalized.endsWith(")"))
                || (normalized.startsWith("[") && normalized.endsWith("]"))) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        if (normalized.isEmpty()) {
            return Optional.empty();
        }

        String[] parts = splitPair(normalized);
        if (parts.length != 2) {
            return Optional.empty();
        }

        OptionalDouble lat = parseLatitude(parts[0]);
        OptionalDouble lon = parseLongitude(parts[1]);
        if (lat.isPresent() && lon.isPresent()) {
            return Optional.of(new double[]{lat.getAsDouble(), lon.getAsDouble()});
        }
        return Optional.empty();
    }

    private static String[] splitPair(String normalized) {
        if (normalized.contains("،") || normalized.contains(";")) {
            return splitByRegex(normalized, ARABIC_OR_SEMICOLON_SPLIT);
        }
        if (normalized.contains(".")) {
            Pattern separator = normalized.contains(",") ? COMMA_SPLIT_WITH_DOT : WHITESPACE_SPLIT;
            return splitByRegex(normalized, separator);
        }
        // No dot present: only split on comma if whitespace is adjacent (to avoid splitting "30,05")
        if (normalized.matches(".*(\\s+,|,\\s+).*")) {
            return splitByRegex(normalized, PAIR_SPLIT_SEPARATOR);
        }
        if (normalized.matches(".*\\s+.*")) {
            return splitByRegex(normalized, WHITESPACE_SPLIT);
        }
        return new String[0];
    }

    private static String[] splitByRegex(String text, Pattern pattern) {
        String[] parts = pattern.split(text);
        return parts.length == 2 ? parts : new String[0];
    }

    private static OptionalDouble parseBoundedCoordinate(String rawValue, double min, double max) {
        if (rawValue == null) {
            return OptionalDouble.empty();
        }
        String normalized = normalizeSingleCoordinate(rawValue);
        if (normalized.isEmpty() || !DECIMAL_PATTERN.matcher(normalized).matches()) {
            return OptionalDouble.empty();
        }
        try {
            double parsed = Double.parseDouble(normalized);
            if (!Double.isFinite(parsed) || parsed < min || parsed > max) {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(parsed == 0.0 ? 0.0 : parsed);
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
    }

    private static String normalizeSingleCoordinate(String rawValue) {
        String s = normalizeBase(rawValue);
        if (s.indexOf('.') == -1) {
            int firstComma = s.indexOf(',');
            if (firstComma != -1 && s.indexOf(',', firstComma + 1) == -1) {
                s = s.replace(',', '.');
            }
        }
        return s;
    }

    private static String normalizeBase(String rawValue) {
        StringBuilder sb = new StringBuilder(rawValue.length());
        for (int i = 0; i < rawValue.length(); i++) {
            appendNormalizedChar(sb, rawValue.charAt(i));
        }
        return sb.toString().trim();
    }

    private static void appendNormalizedChar(StringBuilder sb, char c) {
        if (isIgnoredBidiOrBomChar(c)) {
            return;
        }
        if (c >= '\u0660' && c <= '\u0669') {
            // Arabic-Indic digits (U+0660..U+0669)
            sb.append((char) ('0' + (c - '\u0660')));
        } else if (c >= '\u06F0' && c <= '\u06F9') {
            // Extended Arabic-Indic / Persian digits (U+06F0..U+06F9)
            sb.append((char) ('0' + (c - '\u06F0')));
        } else if (c == '\u066B') {
            // Arabic decimal separator
            sb.append('.');
        } else if (c == '\u2212' || c == '\u2013' || c == '\u2014') {
            // Unicode minus / en-dash / em-dash
            sb.append('-');
        } else {
            sb.append(c);
        }
    }

    private static boolean isIgnoredBidiOrBomChar(char c) {
        return c == '\u200E' || c == '\u200F' || c == '\u061C' || c == '\uFEFF';
    }
}
