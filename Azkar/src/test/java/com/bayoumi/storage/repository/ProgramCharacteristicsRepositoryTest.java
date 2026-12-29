package com.bayoumi.storage.repository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.Assert.assertEquals;

public class ProgramCharacteristicsRepositoryTest {

    private Connection connection;
    private ProgramCharacteristicsRepository repository;

    @Before
    public void setUp() throws Exception {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE program_characteristics (ID TEXT);");
            statement.execute("INSERT INTO program_characteristics (ID) VALUES ('');");
        }
        repository = new ProgramCharacteristicsRepository(() -> connection);
    }

    @After
    public void tearDown() throws Exception {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void readIdReturnsEmptyStringWhenUnsetAndReadsUpdatedId() throws Exception {
        assertEquals("", repository.readId());

        repository.updateId("user-123");
        assertEquals("user-123", repository.readId());
    }

    @Test(expected = SQLException.class)
    public void throwsSqlExceptionWhenConnectionIsNull() throws Exception {
        new ProgramCharacteristicsRepository(() -> null).readId();
    }
}
