package com.bayoumi.storage.repository;

import com.bayoumi.models.location.City;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CityRepositoryTest {

    private Connection connection;
    private CityRepository repository;

    @Before
    public void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE cityd (country VARCHAR, city VARCHAR, latitude DOUBLE, longitude DOUBLE, time_zone DOUBLE DEFAULT 0, locId INTEGER PRIMARY KEY, Ar_Name VARCHAR)");
            stmt.execute("INSERT INTO cityd VALUES ('EG', 'Cairo', 30.0444, 31.2357, 2.0, 1, 'القاهرة')");
            stmt.execute("INSERT INTO cityd VALUES ('EG', 'Alexandria', 31.2001, 29.9187, 2.0, 2, 'الإسكندرية')");
            stmt.execute("INSERT INTO cityd VALUES ('EG', 'Cairo', 30.0444, 31.2357, 2.0, 3, 'القاهرة')");
            stmt.execute("INSERT INTO cityd VALUES ('SA', 'Makkah', 21.3891, 39.8579, 3.0, 4, 'مكة')");
        }
        repository = new CityRepository(() -> connection);
    }

    @After
    public void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void findByCountry_returnsGroupedCitiesAndKeepsConnectionOpen() throws SQLException {
        List<City> cities = repository.findByCountry("EG");
        assertFalse(connection.isClosed());
        assertEquals(2, cities.size());
        assertTrue(repository.findByCountry("' OR '1'='1").isEmpty());
    }

    @Test
    public void findByEnglishNameAndCountry_returnsMatchingCityOrNull() throws SQLException {
        City cairo = repository.findByEnglishNameAndCountry("Cairo", "EG");
        assertFalse(connection.isClosed());
        assertNotNull(cairo);
        assertEquals("EG", cairo.getCountryCode());
        assertEquals("Cairo", cairo.getEnglishName());
        assertEquals("القاهرة", cairo.getArabicName());
        assertEquals(30.0444, cairo.getLatitude(), 1e-6);
        assertEquals(31.2357, cairo.getLongitude(), 1e-6);
        assertEquals(2.0, cairo.getTimezone(), 1e-6);
        assertNull(repository.findByEnglishNameAndCountry("Cairo", "SA"));
    }
}
