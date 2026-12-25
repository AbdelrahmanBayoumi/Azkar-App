package com.bayoumi.models.settings;

import javafx.geometry.Pos;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

public enum NotificationPosition {
    TOP_RIGHT(Pos.TOP_RIGHT, "أعلى اليمين", "Top Right"),
    BOTTOM_RIGHT(Pos.BOTTOM_RIGHT, "أسفل اليمين", "Bottom Right"),
    TOP_LEFT(Pos.TOP_LEFT, "أعلى اليسار", "Top Left"),
    BOTTOM_LEFT(Pos.BOTTOM_LEFT, "أسفل اليسار", "Bottom Left"),
    CENTER(Pos.CENTER, "في المنتصف", "Center"),
    RANDOM(null, "عشوائي", "Random");

    private static final List<Pos> FIXED_POSITIONS = Arrays.asList(
            Pos.TOP_RIGHT, Pos.BOTTOM_RIGHT, Pos.TOP_LEFT, Pos.BOTTOM_LEFT, Pos.CENTER
    );

    private final Pos fixedPos;
    private final String arabicLabel;
    private final String englishLabel;

    NotificationPosition(Pos fixedPos, String arabicLabel, String englishLabel) {
        this.fixedPos = fixedPos;
        this.arabicLabel = arabicLabel;
        this.englishLabel = englishLabel;
    }

    public Pos resolvePosition(Random random) {
        if (fixedPos != null) {
            return fixedPos;
        }
        Random effectiveRandom = random != null ? random : ThreadLocalRandom.current();
        return FIXED_POSITIONS.get(effectiveRandom.nextInt(FIXED_POSITIONS.size()));
    }

    public String getArabicLabel() {
        return arabicLabel;
    }

    public String getEnglishLabel() {
        return englishLabel;
    }

    /**
     * Cases: null/blank preference, all 5 legacy Pos names, RANDOM, unknown string.
     */
    public static NotificationPosition fromPreference(String rawValue) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return BOTTOM_RIGHT;
        }
        String normalized = rawValue.trim();
        for (NotificationPosition candidate : values()) {
            if (candidate.name().equalsIgnoreCase(normalized)) {
                return candidate;
            }
        }
        return BOTTOM_RIGHT;
    }
}
