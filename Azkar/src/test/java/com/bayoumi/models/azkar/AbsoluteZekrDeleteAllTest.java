package com.bayoumi.models.azkar;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class AbsoluteZekrDeleteAllTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void deleteAllFromDatabaseClearsCurrentListWithoutTouchingDefaults() throws Exception {
        File dbFile = tempFolder.newFile("test.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL);");
            statement.execute("CREATE TABLE absolute_zekr_default (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT NOT NULL);");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله'), ('الحمد لله');");
            statement.execute("INSERT INTO absolute_zekr_default (text) VALUES ('سبحان الله وبحمده');");

            assertEquals(2, countRows(statement, "absolute_zekr"));

            AbsoluteZekr.deleteAllFromDatabase(connection);

            assertEquals(0, countRows(statement, "absolute_zekr"));
            assertEquals(1, countRows(statement, "absolute_zekr_default"));

            // Restoring defaults after deleteAll repopulates absolute_zekr cleanly.
            statement.execute("INSERT INTO absolute_zekr SELECT * FROM absolute_zekr_default;");
            assertEquals(1, countRows(statement, "absolute_zekr"));

            // Calling deleteAllFromDatabase on an already cleared table succeeds cleanly.
            AbsoluteZekr.deleteAllFromDatabase(connection);
            assertEquals(0, countRows(statement, "absolute_zekr"));
        }
    }

    @Test
    public void deleteAllInProgressDefaultsToFalse() {
        assertFalse(AbsoluteZekr.deleteAllInProgressProperty().get());
    }

    private int countRows(Statement statement, String tableName) throws Exception {
        try (ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + tableName)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
