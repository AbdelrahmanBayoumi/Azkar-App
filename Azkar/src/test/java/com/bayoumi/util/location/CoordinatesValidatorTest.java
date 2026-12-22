package com.bayoumi.util.location;

import org.junit.Test;

import java.util.Optional;
import java.util.OptionalDouble;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CoordinatesValidatorTest {

    @Test
    public void parseLatitude_acceptsValidValuesAndBoundaries() {
        assertEquals(30.0444, CoordinatesValidator.parseLatitude("30.0444").getAsDouble(), 0.00001);
        assertEquals(-90.0, CoordinatesValidator.parseLatitude("-90").getAsDouble(), 0.00001);
        assertEquals(90.0, CoordinatesValidator.parseLatitude("90.0").getAsDouble(), 0.00001);
        assertEquals(0, Double.compare(0.0, CoordinatesValidator.parseLatitude("-0.0").getAsDouble()));
    }

    @Test
    public void parseLongitude_acceptsValidValuesAndBoundaries() {
        assertEquals(31.2357, CoordinatesValidator.parseLongitude("31.2357").getAsDouble(), 0.00001);
        assertEquals(-180.0, CoordinatesValidator.parseLongitude("-180").getAsDouble(), 0.00001);
        assertEquals(180.0, CoordinatesValidator.parseLongitude("180.0").getAsDouble(), 0.00001);
        assertEquals(0, Double.compare(0.0, CoordinatesValidator.parseLongitude("-0.0").getAsDouble()));
    }

    @Test
    public void parse_normalizesArabicIndicPersianUnicodeMinusAndCommaDecimal() {
        assertEquals(30.05, CoordinatesValidator.parseLatitude("٣٠.٠٥").getAsDouble(), 0.00001);
        assertEquals(30.05, CoordinatesValidator.parseLatitude("٣٠٫٠٥").getAsDouble(), 0.00001);
        assertEquals(29.9187, CoordinatesValidator.parseLongitude("۲۹.۹۱۸۷").getAsDouble(), 0.00001);
        assertEquals(-33.8688, CoordinatesValidator.parseLatitude("−33.8688").getAsDouble(), 0.00001);
        assertEquals(30.05, CoordinatesValidator.parseLatitude("30,05").getAsDouble(), 0.00001);
        assertEquals(31.25, CoordinatesValidator.parseLongitude("\u200E31.25\u200F").getAsDouble(), 0.00001);
    }

    @Test
    public void parse_rejectsInvalidAndOutOfRangeValues() {
        assertFalse(CoordinatesValidator.parseLatitude(null).isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("   ").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("abc").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("NaN").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("Infinity").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("30.0d").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("31.0f").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("0x1p4").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("-90.01").isPresent());
        assertFalse(CoordinatesValidator.parseLatitude("90.01").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("-180.01").isPresent());
        assertFalse(CoordinatesValidator.parseLongitude("180.01").isPresent());
        OptionalDouble bad = CoordinatesValidator.parseLatitude("30,05,10");
        assertFalse(bad.isPresent());
    }

    @Test
    public void parseCoordinatePair_handlesGoogleMapsFormats() {
        Optional<double[]> standard = CoordinatesValidator.parseCoordinatePair("31.2001, 29.9187");
        assertTrue(standard.isPresent());
        assertEquals(31.2001, standard.get()[0], 0.00001);
        assertEquals(29.9187, standard.get()[1], 0.00001);

        Optional<double[]> tight = CoordinatesValidator.parseCoordinatePair("31.2001,29.9187");
        assertTrue(tight.isPresent());
        assertEquals(31.2001, tight.get()[0], 0.00001);
        assertEquals(29.9187, tight.get()[1], 0.00001);

        Optional<double[]> parens = CoordinatesValidator.parseCoordinatePair("(30.0444, 31.2357)");
        assertTrue(parens.isPresent());
        assertEquals(30.0444, parens.get()[0], 0.00001);
        assertEquals(31.2357, parens.get()[1], 0.00001);

        Optional<double[]> arabic = CoordinatesValidator.parseCoordinatePair("٣١.٢٠٠١، ٢٩.٩١٨٧");
        assertTrue(arabic.isPresent());
        assertEquals(31.2001, arabic.get()[0], 0.00001);
        assertEquals(29.9187, arabic.get()[1], 0.00001);

        Optional<double[]> spaces = CoordinatesValidator.parseCoordinatePair("31.2001 29.9187");
        assertTrue(spaces.isPresent());
        assertEquals(31.2001, spaces.get()[0], 0.00001);
        assertEquals(29.9187, spaces.get()[1], 0.00001);
    }

    @Test
    public void parseCoordinatePair_doesNotSplitSingleCommaDecimalOrInvalidPairs() {
        assertFalse(CoordinatesValidator.parseCoordinatePair("30,05").isPresent());
        assertFalse(CoordinatesValidator.parseCoordinatePair("30.05").isPresent());
        assertFalse(CoordinatesValidator.parseCoordinatePair("95.0, 31.0").isPresent());
        assertFalse(CoordinatesValidator.parseCoordinatePair("30.0, 190.0").isPresent());
        assertFalse(CoordinatesValidator.parseCoordinatePair("Alexandria, Egypt").isPresent());
    }

    @Test
    public void formatCoordinate_avoidsScientificNotationAndNormalizesZero() {
        assertEquals("-0.0005", CoordinatesValidator.formatCoordinate(-0.0005));
        assertEquals("0.0001", CoordinatesValidator.formatCoordinate(0.0001));
        assertEquals("0", CoordinatesValidator.formatCoordinate(-0.0));
        assertEquals("0", CoordinatesValidator.formatCoordinate(0.0));
        assertEquals("30.05", CoordinatesValidator.formatCoordinate(30.0500));
        assertEquals("30", CoordinatesValidator.formatCoordinate(30.0));

        double[] samples = {-0.0005, 0.0001, -0.0, 0.0, 30.0500, -90.0, 90.0};
        for (double sample : samples) {
            String formatted = CoordinatesValidator.formatCoordinate(sample);
            OptionalDouble parsedLat = CoordinatesValidator.parseLatitude(formatted);
            OptionalDouble parsedLon = CoordinatesValidator.parseLongitude(formatted);
            assertTrue("Expected latitude to round-trip: " + formatted, parsedLat.isPresent());
            assertTrue("Expected longitude to round-trip: " + formatted, parsedLon.isPresent());
            double expected = sample == 0.0 ? 0.0 : sample;
            assertEquals(expected, parsedLat.getAsDouble(), 0.0);
            assertEquals(expected, parsedLon.getAsDouble(), 0.0);
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void formatCoordinate_rejectsNaN() {
        CoordinatesValidator.formatCoordinate(Double.NaN);
    }

    @Test(expected = IllegalArgumentException.class)
    public void formatCoordinate_rejectsPositiveInfinity() {
        CoordinatesValidator.formatCoordinate(Double.POSITIVE_INFINITY);
    }

    @Test(expected = IllegalArgumentException.class)
    public void formatCoordinate_rejectsNegativeInfinity() {
        CoordinatesValidator.formatCoordinate(Double.NEGATIVE_INFINITY);
    }
}
