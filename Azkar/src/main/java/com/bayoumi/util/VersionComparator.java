package com.bayoumi.util;

public class VersionComparator {

    public static boolean isNewerVersion(String latestVersion, String storedVersion) {
        final ParsedVersion latest = parse(latestVersion);
        final ParsedVersion stored = parse(storedVersion);
        if (latest == null || stored == null) {
            // A malformed version must never be treated as an available update.
            return false;
        }

        final int comparison = compareNumbers(latest.numbers, stored.numbers);
        if (comparison != 0) {
            return comparison > 0;
        }
        return isNewerPreRelease(latest, stored);
    }

    private static int compareNumbers(int[] latest, int[] stored) {
        final int segmentCount = Math.max(latest.length, stored.length);
        for (int i = 0; i < segmentCount; i++) {
            final int latestNumber = i < latest.length ? latest[i] : 0;
            final int storedNumber = i < stored.length ? stored[i] : 0;
            if (latestNumber != storedNumber) {
                return Integer.compare(latestNumber, storedNumber);
            }
        }
        return 0;
    }

    private static boolean isNewerPreRelease(ParsedVersion latest, ParsedVersion stored) {
        if (latest.preRelease == null && stored.preRelease == null) {
            return false;
        }
        if (latest.preRelease == null) {
            return true;
        }
        if (stored.preRelease == null) {
            return false;
        }
        return latest.preRelease.compareTo(stored.preRelease) > 0;
    }

    private static ParsedVersion parse(String version) {
        if (version == null) {
            return null;
        }
        final String normalized = stripPrefix(version.trim(), "v");
        if (normalized.isEmpty()) {
            return null;
        }
        final int separator = normalized.indexOf('-');
        final String numericPart = separator >= 0 ? normalized.substring(0, separator) : normalized;
        final String preRelease = separator >= 0 ? normalized.substring(separator + 1) : null;
        if (preRelease != null && preRelease.isEmpty()) {
            return null;
        }
        final int[] numbers = parseNumbers(numericPart);
        return numbers == null ? null : new ParsedVersion(numbers, preRelease);
    }

    private static int[] parseNumbers(String numericPart) {
        final String[] parts = numericPart.split("\\.", -1);
        final int[] numbers = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].matches("[0-9]+")) {
                return null;
            }
            try {
                numbers[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return numbers;
    }

    private static String stripPrefix(String version, String prefix) {
        if (version.startsWith(prefix)) {
            return version.substring(prefix.length());
        }
        return version;
    }

    private static final class ParsedVersion {
        private final int[] numbers;
        private final String preRelease;

        private ParsedVersion(int[] numbers, String preRelease) {
            this.numbers = numbers;
            this.preRelease = preRelease;
        }
    }
}
