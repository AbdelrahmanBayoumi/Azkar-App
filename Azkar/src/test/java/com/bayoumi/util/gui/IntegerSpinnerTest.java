package com.bayoumi.util.gui;

import javafx.util.StringConverter;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IntegerSpinnerTest {

    @Test
    public void isAllowedSpinnerText_acceptsEmptyAndValidDigitsOnly() {
        assertTrue(IntegerSpinner.isAllowedSpinnerText(""));
        assertTrue(IntegerSpinner.isAllowedSpinnerText("0"));
        assertTrue(IntegerSpinner.isAllowedSpinnerText("59"));
        assertTrue(IntegerSpinner.isAllowedSpinnerText(String.valueOf(Integer.MAX_VALUE)));
    }

    @Test
    public void isAllowedSpinnerText_rejectsOverflowGroupedAndNonDigits() {
        assertFalse(IntegerSpinner.isAllowedSpinnerText("12000000000"));
        assertFalse(IntegerSpinner.isAllowedSpinnerText("1,000"));
        assertFalse(IntegerSpinner.isAllowedSpinnerText("-5"));
        assertFalse(IntegerSpinner.isAllowedSpinnerText("12a"));
    }

    @Test
    public void createSafeConverter_handlesNullEmptyAndOverflow() {
        StringConverter<Integer> converter = IntegerSpinner.createSafeConverter();
        assertEquals("0", converter.toString(null));
        assertEquals("15", converter.toString(15));
        assertEquals(Integer.valueOf(0), converter.fromString(null));
        assertEquals(Integer.valueOf(0), converter.fromString("   "));
        assertEquals(Integer.valueOf(0), converter.fromString("12000000000"));
        assertEquals(Integer.valueOf(0), converter.fromString("1,000"));
        assertEquals(Integer.valueOf(25), converter.fromString(" 25 "));
    }
}
