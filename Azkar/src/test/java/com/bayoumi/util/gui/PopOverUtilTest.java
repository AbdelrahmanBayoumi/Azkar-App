package com.bayoumi.util.gui;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PopOverUtilTest {

    @Test
    public void hidesOnlyWhenNeitherTriggerNorPopOverIsHovered() {
        assertTrue(PopOverUtil.shouldHide(false, false));
        assertFalse(PopOverUtil.shouldHide(true, false));
        assertFalse(PopOverUtil.shouldHide(false, true));
        assertFalse(PopOverUtil.shouldHide(true, true));
    }

    @Test
    public void hideDelayProvidesPositiveHoverGraceWindow() {
        assertTrue(PopOverUtil.HIDE_DELAY_MILLIS >= 150.0 && PopOverUtil.HIDE_DELAY_MILLIS <= 500.0);
    }
}
