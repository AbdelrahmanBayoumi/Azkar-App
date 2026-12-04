package com.bayoumi.services.update;

import com.bayoumi.util.VersionComparator;

public final class UpdateSkipPolicy {

    private UpdateSkipPolicy() {
    }

    public static boolean shouldHideAutomaticPrompt(String skippedVersion, String offeredVersion) {
        if (isBlank(skippedVersion) || isBlank(offeredVersion)) {
            return false;
        }
        try {
            return !VersionComparator.isNewerVersion(offeredVersion, skippedVersion);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public static boolean shouldClearSkippedVersion(String skippedVersion, String offeredVersion) {
        if (isBlank(skippedVersion) || isBlank(offeredVersion)) {
            return false;
        }
        try {
            return VersionComparator.isNewerVersion(offeredVersion, skippedVersion);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
