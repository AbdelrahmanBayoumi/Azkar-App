package com.bayoumi.storage.repository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OnboardingRepositoryTest {

    private Connection connection;
    private OnboardingRepository repository;

    @Before
    public void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE onboarding (isFirstTimeOpened INTEGER)");
            stmt.execute("INSERT INTO onboarding (isFirstTimeOpened) VALUES (1)");
        }
        repository = new OnboardingRepository(() -> connection);
    }

    @After
    public void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void readAndUpdateFirstTimeOpened_persistsStateAndKeepsConnectionOpen() throws SQLException {
        assertTrue(repository.readIsFirstTimeOpened());

        repository.updateFirstTimeOpened(0);
        assertFalse(connection.isClosed());
        assertFalse(repository.readIsFirstTimeOpened());

        repository.updateFirstTimeOpened(1);
        assertFalse(connection.isClosed());
        assertTrue(repository.readIsFirstTimeOpened());
    }

    @Test
    public void readIsFirstTimeOpened_returnsFalseWhenTableEmpty() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM onboarding");
        }
        assertFalse(repository.readIsFirstTimeOpened());
    }
}
