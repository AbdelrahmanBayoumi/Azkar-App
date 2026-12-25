package com.bayoumi.controllers.components;

import com.bayoumi.models.location.City;
import com.bayoumi.models.location.Country;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SelectLocationValidationTest {

    @Test
    public void hasValidManualSelection_returnsFalseWhenAnyValueIsNull() {
        Country country = new Country("EG", "Egypt", "مصر", false);
        City city = new City("EG", "Egypt", "Cairo", "القاهرة", 30.0444, 31.2357, 2.0);

        assertFalse(SelectLocationController.hasValidManualSelection(null, null));
        assertFalse(SelectLocationController.hasValidManualSelection(country, null));
        assertFalse(SelectLocationController.hasValidManualSelection(null, city));
    }

    @Test
    public void hasValidManualSelection_returnsTrueWhenBothValuesPresent() {
        Country country = new Country("EG", "Egypt", "مصر", false);
        City city = new City("EG", "Egypt", "Cairo", "القاهرة", 30.0444, 31.2357, 2.0);

        assertTrue(SelectLocationController.hasValidManualSelection(country, city));
    }
}
