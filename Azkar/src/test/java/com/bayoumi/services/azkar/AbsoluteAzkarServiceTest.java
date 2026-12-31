package com.bayoumi.services.azkar;

import com.bayoumi.models.azkar.AbsoluteZekr;
import com.bayoumi.storage.repository.AbsoluteZekrRepository;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class AbsoluteAzkarServiceTest {

    private Connection connection;
    private AbsoluteAzkarService service;

    @Before
    public void setUp() throws Exception {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL);");
            statement.execute("CREATE TABLE absolute_zekr_default (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL);");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله'), ('الحمد لله');");
            statement.execute("INSERT INTO absolute_zekr_default (text) VALUES ('أستغفر الله');");
        }
        service = new AbsoluteAzkarService(new AbsoluteZekrRepository(() -> connection));
    }

    @After
    public void tearDown() throws Exception {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void reloadReturnsImmutableSnapshotAndCyclesSafely() throws Exception {
        List<AbsoluteZekr> snapshot = service.reload();
        assertEquals(2, snapshot.size());
        try {
            snapshot.add(new AbsoluteZekr(99, "mutated"));
            fail("Snapshot must be immutable");
        } catch (UnsupportedOperationException expected) {
            // expected
        }

        assertEquals("سبحان الله", service.nextZekr().get().getText());
        assertEquals("الحمد لله", service.nextZekr().get().getText());
        assertEquals("سبحان الله", service.nextZekr().get().getText());
        assertTrue(service.randomZekr(new Random(0)).isPresent());
    }

    @Test
    public void deleteAllEmptiesSnapshotSafelyAndRestoreRecovers() throws Exception {
        service.deleteAll();
        assertTrue(service.reload().isEmpty());
        assertFalse(service.nextZekr().isPresent());
        assertFalse(service.randomZekr(new Random(0)).isPresent());

        service.restoreDefaults();
        List<AbsoluteZekr> restored = service.reload();
        assertEquals(1, restored.size());
        Optional<AbsoluteZekr> next = service.nextZekr();
        assertTrue(next.isPresent());
        assertEquals("أستغفر الله", next.get().getText());
    }
}
