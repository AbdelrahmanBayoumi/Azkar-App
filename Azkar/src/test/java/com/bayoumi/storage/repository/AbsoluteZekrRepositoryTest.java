package com.bayoumi.storage.repository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AbsoluteZekrRepositoryTest {

    private Connection connection;
    private AbsoluteZekrRepository repository;

    @Before
    public void setUp() throws Exception {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL);");
            statement.execute("CREATE TABLE absolute_zekr_default (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL);");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله'), ('الحمد لله');");
            statement.execute("INSERT INTO absolute_zekr_default (text) VALUES ('سبحان الله وبحمده'), ('أستغفر الله');");
        }
        repository = new AbsoluteZekrRepository(() -> connection);
    }

    @After
    public void tearDown() throws Exception {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void findAllInsertUpdateAndDeleteWorkAsExpected() throws Exception {
        List<AbsoluteZekrRecord> initial = repository.findAll();
        assertEquals(2, initial.size());
        assertEquals("سبحان الله", initial.get(0).getText());

        repository.insert("الله أكبر");
        List<AbsoluteZekrRecord> afterInsert = repository.findAll();
        assertEquals(3, afterInsert.size());
        int insertedId = afterInsert.get(2).getId();

        repository.updateText(insertedId, "لا إله إلا الله");
        List<AbsoluteZekrRecord> afterUpdate = repository.findAll();
        assertEquals("لا إله إلا الله", afterUpdate.get(2).getText());

        repository.deleteById(insertedId);
        assertEquals(2, repository.findAll().size());
    }

    @Test
    public void deleteAllAndRestoreDefaultsWorkAsExpected() throws Exception {
        repository.deleteAll();
        assertTrue(repository.findAll().isEmpty());

        repository.restoreDefaults();
        List<AbsoluteZekrRecord> restored = repository.findAll();
        assertEquals(2, restored.size());
        assertEquals("سبحان الله وبحمده", restored.get(0).getText());
        assertEquals("أستغفر الله", restored.get(1).getText());
    }

    @Test(expected = SQLException.class)
    public void throwsSqlExceptionWhenConnectionIsNull() throws Exception {
        new AbsoluteZekrRepository(() -> null).findAll();
    }
}
