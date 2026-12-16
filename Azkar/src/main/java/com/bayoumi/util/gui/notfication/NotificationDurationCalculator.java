package com.bayoumi.util.gui.notfication;

public class NotificationDurationCalculator {

    public static final int MIN_DURATION_SECONDS = 4;
    public static final int MAX_DURATION_SECONDS = 60;
    private static final int WORDS_PER_SECOND = 3;
    private static final int BASE_SECONDS = 3;

    private NotificationDurationCalculator() {
    }

    /**
     * Cases: null, empty/whitespace, short 1-3 words (clamped to 4s), medium text, long text (capped at 60s).
     */
    public static int calculateSeconds(String text) {
        if (text == null || text.trim().isEmpty()) {
            return MIN_DURATION_SECONDS;
        }
        String[] rawTokens = text.trim().split("[\\s\\p{Punct}،؛؟…]+");
        int wordCount = 0;
        for (String token : rawTokens) {
            if (!token.isEmpty()) {
                wordCount++;
            }
        }
        if (wordCount == 0) {
            return MIN_DURATION_SECONDS;
        }
        int estimatedSeconds = (wordCount / WORDS_PER_SECOND) + BASE_SECONDS;
        return Math.max(MIN_DURATION_SECONDS, Math.min(MAX_DURATION_SECONDS, estimatedSeconds));
    }

    public static int resolveDurationSeconds(boolean autoDuration, int fixedDurationSeconds, String text) {
        return autoDuration ? calculateSeconds(text) : Math.max(1, fixedDurationSeconds);
    }
}
