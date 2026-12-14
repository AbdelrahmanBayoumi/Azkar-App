package com.bayoumi.util.location;

import org.junit.Test;

import java.util.OptionalDouble;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CoordinatesValidatorTest {

    @Test
    public void acceptsValidLatitudeAndLongitudeIncludingExactBoundaries() {
        OptionalDouble lat = CoordinatesValidator.parseLatitude("30.0444");
        OptionalDouble lon = CoordinatesValidator.parseLongitude(" 31.2357 ");
        assertTrue(lat.isPresent());
        assertTrue(lon.isPresent());
        assertEquals(30.0444, lat.getAsDouble(), 0.0001);
        assertEquals(31.2357, lon.getAsDouble(), 0.0001);

        assertTrue(CoordinatesValidator.parseLatitude("-90").isPresent());
        assertTrue(CoordinatesValidator.parseLatitude("90").isPresent());
        assertTrue(CoordinatesValidator.parseLongitude("-180").isPresent());
        assertTrue(CoordinatesValidator.parseLongitude("180").isPresent());
    }

    @Test
    public void rejectsNullBlankNonNumericNonFiniteAndOutOfRangeValues() {
        assertFalse(CoordinatesValidator.parseLatitude(null).isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("  ").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("abc").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("NaN").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("Infinity").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("-90.01").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("90.01").isPresent());

        assertFalse(CoordinatesValidator.parseLongitude(null).isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("Infinity").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("-180.01").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("180.01").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("30.0d").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("31.0f").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("0x1p4").isPresent());
        assertEquals(0, Double.compare(0.0, CoordinatesValidator.parseLatitude("-0.0").getAsDouble()));
    }
}
