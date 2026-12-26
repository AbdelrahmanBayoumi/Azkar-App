package com.bayoumi.storage.repository;

import com.bayoumi.models.settings.PrayerTimeSettings.Method;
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

public class PrayerMethodRepositoryTest {

    private Connection connection;
    private PrayerMethodRepository repository;

    @Before
    public void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE prayertimes_methods (id INTEGER PRIMARY KEY, arabic_name VARCHAR, english_name VARCHAR, value VARCHAR)");
            stmt.execute("INSERT INTO prayertimes_methods VALUES (1, 'مصر', 'Egyptian', 'Egypt')");
            stmt.execute("INSERT INTO prayertimes_methods VALUES (2, 'أم القرى', 'Umm al-Qura', 'Makkah')");
            stmt.execute("INSERT INTO prayertimes_methods VALUES (3, 'بدون قيمة', 'NullValue', NULL)");
        }
        repository = new PrayerMethodRepository(() -> connection);
    }

    @After
    public void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void findByValueAndId_returnMethodOrNullAndKeepConnectionOpen() throws SQLException {
        Method byValue = repository.findByValue("Egypt");
        assertFalse(connection.isClosed());
        assertNotNull(byValue);
        assertEquals(1, byValue.getId());
        assertEquals("مصر", byValue.getArabicName());
        assertEquals("Egyptian", byValue.getEnglishName());
        assertEquals("Egypt", byValue.getValue());

        Method byId = repository.findById(2);
        assertNotNull(byId);
        assertEquals(2, byId.getId());
        assertEquals("أم القرى", byId.getArabicName());
        assertEquals("Umm al-Qura", byId.getEnglishName());
        assertEquals("Makkah", byId.getValue());

        assertNull(repository.findByValue("' OR '1'='1"));
        assertNull(repository.findById(999));
    }

    @Test
    public void findAllWithValue_excludesNullValues() throws SQLException {
        List<Method> methods = repository.findAllWithValue();
        assertFalse(connection.isClosed());
        assertEquals(2, methods.size());
    }

    @Test(expected = SQLException.class)
    public void findByValue_throwsSqlExceptionWhenConnectionNull() throws SQLException {
        new PrayerMethodRepository(() -> null).findByValue("Egypt");
    }
}
