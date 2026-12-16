package com.bayoumi.util.gui.notfication;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NotificationDurationCalculatorTest {

    @Test
    public void returnsMinimumDurationForNullOrBlankText() {
        assertEquals(NotificationDurationCalculator.MIN_DURATION_SECONDS, NotificationDurationCalculator.calculateSeconds(null));
        assertEquals(NotificationDurationCalculator.MIN_DURATION_SECONDS, NotificationDurationCalculator.calculateSeconds(""));
        assertEquals(NotificationDurationCalculator.MIN_DURATION_SECONDS, NotificationDurationCalculator.calculateSeconds("   \n\t "));
    }

    @Test
    public void scalesLinearlyWithWordCountAndClampsToBounds() {
        assertEquals(4, NotificationDurationCalculator.calculateSeconds("سبحان الله"));
        assertEquals(5, NotificationDurationCalculator.calculateSeconds("لا إله إلا الله وحده لا"));
        assertEquals(7, NotificationDurationCalculator.calculateSeconds("one two three four five six seven eight nine ten eleven twelve"));
    }

    @Test
    public void capsLongAzkarAtMaximumDuration() {
        StringBuilder veryLongText = new StringBuilder();
        for (int i = 0; i < 250; i++) {
            veryLongText.append("word ");
        }
        assertEquals(NotificationDurationCalculator.MAX_DURATION_SECONDS,
                NotificationDurationCalculator.calculateSeconds(veryLongText.toString()));
    }

    @Test
    public void resolvesAutoOrFixedDurationAndIgnoresPunctuationTokens() {
        assertEquals(4, NotificationDurationCalculator.calculateSeconds("... ، ؛ ؟"));
        assertEquals(5, NotificationDurationCalculator.calculateSeconds("سبحان الله ، الحمد لله ، الله أكبر"));
        assertEquals(5, NotificationDurationCalculator.calculateSeconds("أستغفر الله..أستغفر الله..أستغفر الله"));
        assertEquals(1, NotificationDurationCalculator.resolveDurationSeconds(false, 0, "سبحان الله"));
        assertEquals(15, NotificationDurationCalculator.resolveDurationSeconds(false, 15, "سبحان الله"));
        assertEquals(7, NotificationDurationCalculator.resolveDurationSeconds(
                true, 15, "one two three four five six seven eight nine ten eleven twelve"));
    }
}
