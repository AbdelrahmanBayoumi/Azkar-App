package com.bayoumi.models.settings;

public enum NotificationSize {
    XS(13, new BoxDimensions(250, 380, 250, 14), "صغير جدًا", "Extra Small"),
    S(15, new BoxDimensions(290, 440, 290, 16), "صغير", "Small"),
    M(17, new BoxDimensions(330, 500, 330, 20), "متوسط", "Medium"),
    L(20, new BoxDimensions(390, 580, 410, 22), "كبير", "Large"),
    XL(24, new BoxDimensions(450, 660, 480, 24), "كبير جدًا", "Extra Large");

    private static final class BoxDimensions {
        private final int minWidth;
        private final int maxWidth;
        private final int textMaxWidth;
        private final int padding;

        private BoxDimensions(int minWidth, int maxWidth, int textMaxWidth, int padding) {
            this.minWidth = minWidth;
            this.maxWidth = maxWidth;
            this.textMaxWidth = textMaxWidth;
            this.padding = padding;
        }
    }

    private final int fontSize;
    private final BoxDimensions dimensions;
    private final String arabicLabel;
    private final String englishLabel;

    NotificationSize(int fontSize, BoxDimensions dimensions, String arabicLabel, String englishLabel) {
        this.fontSize = fontSize;
        this.dimensions = dimensions;
        this.arabicLabel = arabicLabel;
        this.englishLabel = englishLabel;
    }

    public int getFontSize() {
        return fontSize;
    }

    public int getMinWidth() {
        return dimensions.minWidth;
    }

    public int getMaxWidth() {
        return dimensions.maxWidth;
    }

    public int getTextMaxWidth() {
        return dimensions.textMaxWidth;
    }

    public int getPadding() {
        return dimensions.padding;
    }

    public String getArabicLabel() {
        return arabicLabel;
    }

    public String getEnglishLabel() {
        return englishLabel;
    }

    /**
     * Cases: null/blank preference, valid XS/S/M/L/XL (any case), unknown value.
     */
    public static NotificationSize fromPreference(String rawValue) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return M;
        }
        String normalized = rawValue.trim();
        for (NotificationSize candidate : values()) {
            if (candidate.name().equalsIgnoreCase(normalized)) {
                return candidate;
            }
        }
        return M;
    }
}
