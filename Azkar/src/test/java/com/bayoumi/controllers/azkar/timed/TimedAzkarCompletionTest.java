package com.bayoumi.controllers.azkar.timed;

import com.bayoumi.storage.preferences.PreferencesType;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TimedAzkarCompletionTest {

    @Test
    public void returnsFalseWhenNotOnLastZekrEvenIfTargetReached() {
        assertFalse(TimedAzkarController.isFinalZekrCompleted(0, 3, 3, 3));
        assertFalse(TimedAzkarController.isFinalZekrCompleted(1, 3, 3, 3));
    }

    @Test
    public void returnsFalseOnLastZekrWhileCountRemainsBelowTarget() {
        assertFalse(TimedAzkarController.isFinalZekrCompleted(2, 3, 0, 3));
        assertFalse(TimedAzkarController.isFinalZekrCompleted(2, 3, 2, 3));
    }

    @Test
    public void returnsTrueWhenLastZekrReachesTargetCount() {
        assertTrue(TimedAzkarController.isFinalZekrCompleted(2, 3, 3, 3));
        assertTrue(TimedAzkarController.isFinalZekrCompleted(0, 1, 1, 1));
    }

    @Test
    public void returnsFalseWhenListEmptyOrTargetCountIsNonPositive() {
        assertFalse(TimedAzkarController.isFinalZekrCompleted(0, 0, 1, 1));
        assertFalse(TimedAzkarController.isFinalZekrCompleted(0, 1, 0, 0));
    }

    @Test
    public void preferenceDefaultsToEnabled() {
        assertEquals("true", PreferencesType.CLOSE_TIMED_AZKAR_ON_COMPLETION.getDefaultValue());
    }
}
