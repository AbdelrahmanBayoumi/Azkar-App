package com.bayoumi.storage.repository;

import com.bayoumi.models.location.Country;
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

public class CountryRepositoryTest {

    private Connection connection;
    private CountryRepository repository;

    @Before
    public void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE Countries (Code VARCHAR PRIMARY KEY, En_Name VARCHAR, Ar_Name VARCHAR, dls INTEGER)");
            stmt.execute("INSERT INTO Countries VALUES ('EG', 'Egypt', 'مصر', 1)");
            stmt.execute("INSERT INTO Countries VALUES ('SA', 'Saudi Arabia', 'السعودية', 0)");
            stmt.execute("INSERT INTO Countries VALUES ('XX', 'NoArabic', '', 0)");
        }
        repository = new CountryRepository(() -> connection);
    }

    @After
    public void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void findAll_sortsByLocaleAndKeepsConnectionOpen() throws SQLException {
        List<Country> english = repository.findAll("en");
        assertFalse(connection.isClosed());
        assertEquals("EG", english.get(0).getCode());
        assertEquals("XX", english.get(1).getCode());
        assertEquals("SA", english.get(2).getCode());

        List<Country> arabic = repository.findAll("ar");
        assertEquals("XX", arabic.get(0).getCode());
        assertEquals("SA", arabic.get(1).getCode());
        assertEquals("EG", arabic.get(2).getCode());
    }

    @Test
    public void findByCodeOrName_supportsExactCodePartialNameAndNull() throws SQLException {
        assertNull(repository.findByCodeOrName(null));
        Country byCode = repository.findByCodeOrName("EG");
        assertNotNull(byCode);
        assertEquals("Egypt", byCode.getEnglishName());
        assertEquals("مصر", byCode.getArabicName());
        assertEquals(true, byCode.isSummerTiming());

        Country byName = repository.findByCodeOrName("Saudi");
        assertNotNull(byName);
        assertEquals("SA", byName.getCode());
        assertEquals("السعودية", byName.getArabicName());
        assertEquals(false, byName.isSummerTiming());
        assertNull(repository.findByCodeOrName("ZZ"));
    }

    @Test
    public void findDisplayNameByCode_fallsBackToEnglishAndResistsInjection() throws SQLException {
        assertEquals("مصر", repository.findDisplayNameByCode("EG"));
        assertEquals("NoArabic", repository.findDisplayNameByCode("XX"));
        assertNull(repository.findDisplayNameByCode("' OR '1'='1"));
    }
}
