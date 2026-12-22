package com.bayoumi.util.web;

import com.bayoumi.models.location.OnlineLocationResult;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LocationSearchServiceTest {

    @Test
    public void parseNominatimResponse_parsesArabicResultsAndDeduplicates() {
        String json = "["
                + "{\"lat\":\"31.1991806\",\"lon\":\"29.8951716\",\"name\":\"الإسكندرية\","
                + "\"display_name\":\"الإسكندرية, 21519, مصر\","
                + "\"address\":{\"city\":\"الإسكندرية\",\"state\":\"الإسكندرية\",\"country\":\"مصر\",\"country_code\":\"eg\"}},"
                + "{\"lat\":\"31.19919\",\"lon\":\"29.89517\",\"name\":\"الإسكندرية\","
                + "\"display_name\":\"الإسكندرية, مصر\","
                + "\"address\":{\"city\":\"الإسكندرية\",\"state\":\"الإسكندرية\",\"country\":\"مصر\",\"country_code\":\"eg\"}},"
                + "{\"lat\":\"999.0\",\"lon\":\"29.0\",\"name\":\"Invalid\","
                + "\"display_name\":\"Invalid\",\"address\":{\"country\":\"EG\"}}"
                + "]";

        List<OnlineLocationResult> results = LocationSearchService.parseNominatimResponse(json);
        assertEquals(1, results.size());
        OnlineLocationResult first = results.get(0);
        assertEquals("الإسكندرية, مصر", first.getDisplayName());
        assertEquals("الإسكندرية", first.getCityName());
        assertEquals("مصر", first.getCountryName());
        assertEquals("EG", first.getCountryCode());
        assertEquals(31.1991806, first.getLatitude(), 0.00001);
        assertEquals(29.8951716, first.getLongitude(), 0.00001);
    }

    @Test
    public void parseNominatimResponse_handlesMissingOptionalFieldsAndMalformedJson() {
        String minimal = "[{\"lat\":\"30.0444\",\"lon\":\"31.2357\",\"display_name\":\"Cairo, Egypt\"}]";
        List<OnlineLocationResult> results = LocationSearchService.parseNominatimResponse(minimal);
        assertEquals(1, results.size());
        assertEquals("Cairo", results.get(0).getCityName());
        assertEquals("Cairo", results.get(0).getDisplayName());

        assertTrue(LocationSearchService.parseNominatimResponse("not-json").isEmpty());
        assertTrue(LocationSearchService.parseNominatimResponse("{}").isEmpty());
        assertTrue(LocationSearchService.parseNominatimResponse("").isEmpty());
    }

    @Test
    public void parsePhotonResponse_usesGeoJsonLonLatOrderAndDeduplicates() {
        String json = "{\"type\":\"FeatureCollection\",\"features\":["
                + "{\"type\":\"Feature\","
                + "\"properties\":{\"name\":\"Alexandria\",\"city\":\"Alexandria\",\"state\":\"Alexandria\",\"country\":\"Egypt\",\"countrycode\":\"eg\"},"
                + "\"geometry\":{\"type\":\"Point\",\"coordinates\":[29.9187,31.2001]}},"
                + "{\"type\":\"Feature\","
                + "\"properties\":{\"name\":\"Alexandria\",\"city\":\"Alexandria\",\"state\":\"Alexandria\",\"country\":\"Egypt\",\"countrycode\":\"EG\"},"
                + "\"geometry\":{\"type\":\"Point\",\"coordinates\":[29.91871,31.20011]}},"
                + "{\"type\":\"Feature\","
                + "\"properties\":{\"name\":\"BadCoord\",\"country\":\"Egypt\",\"countrycode\":\"EG\"},"
                + "\"geometry\":{\"type\":\"Point\",\"coordinates\":[200.0,31.2]}}"
                + "]}";

        List<OnlineLocationResult> results = LocationSearchService.parsePhotonResponse(json);
        assertEquals(1, results.size());
        OnlineLocationResult first = results.get(0);
        assertEquals("Alexandria, Egypt", first.getDisplayName());
        assertEquals("EG", first.getCountryCode());
        assertEquals(31.2001, first.getLatitude(), 0.00001);
        assertEquals(29.9187, first.getLongitude(), 0.00001);

        assertTrue(LocationSearchService.parsePhotonResponse("[]").isEmpty());
        assertTrue(LocationSearchService.parsePhotonResponse("{\"features\":\"bad\"}").isEmpty());
    }
}
