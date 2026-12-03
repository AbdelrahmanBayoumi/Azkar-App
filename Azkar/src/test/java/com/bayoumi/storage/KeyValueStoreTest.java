package com.bayoumi.storage;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.List;

public class KeyValueStoreTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private Connection previousConnection;
    private Connection connection;
    private TestStore store;

    @Before
    public void setUp() throws Exception {
        previousConnection = DatabaseManager.getInstance().con;
        File databaseFile = tempFolder.newFile("key-value.db");
        connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        DatabaseManager.getInstance().con = connection;
        KeyValueStore.resetSqliteFullReport();
        store = new TestStore();
    }

    @After
    public void tearDown() throws Exception {
        if (connection != null) {
            connection.close();
        }
        DatabaseManager.getInstance().con = previousConnection;
        KeyValueStore.resetSqliteFullReport();
    }

    @Test
    public void set_insertsAndUpdatesTheSameKey() throws Exception {
        store.set(TestKey.ALPHA, "first");
        Assert.assertEquals("first", store.get(TestKey.ALPHA));

        store.set(TestKey.ALPHA, "second");
        Assert.assertEquals("second", store.get(TestKey.ALPHA));
        Assert.assertEquals(1, countRows("alpha"));
    }

    @Test
    public void get_storesAndReturnsTheDefaultForMissingKeys() throws Exception {
        Assert.assertEquals("custom-default", store.get(TestKey.BETA, "custom-default"));
        Assert.assertEquals("custom-default", readRaw("beta"));
    }

    @Test
    public void get_replacesUnexpectedEmptyValueWithDefault() throws Exception {
        insertRaw("alpha", "");

        Assert.assertEquals(TestKey.ALPHA.getDefaultValue(), store.get(TestKey.ALPHA));
        Assert.assertEquals(TestKey.ALPHA.getDefaultValue(), readRaw("alpha"));
    }

    @Test
    public void get_preservesEmptyValueForKeysMarkedAsAllowedToBeEmpty() throws Exception {
        // The legacy method name is misleading: the listed keys keep their empty value.
        insertRaw("custom_audio", "");

        Assert.assertEquals("", store.get(TestKey.CUSTOM_AUDIO));
        Assert.assertEquals("", readRaw("custom_audio"));
    }

    @Test
    public void claimSqliteFullReport_allowsOnlyTheFirstReport() {
        KeyValueStore.resetSqliteFullReport();

        Assert.assertTrue(KeyValueStore.claimSqliteFullReport());
        Assert.assertFalse(KeyValueStore.claimSqliteFullReport());
        Assert.assertTrue(KeyValueStore.isSqliteFullReported());
    }

    @Test
    public void set_survivesSqliteFullWithoutLosingThePreviousValue() throws Exception {
        store.set(TestKey.ALPHA, "stable");
        fillDatabaseUntilFull();

        store.set(TestKey.ALPHA, repeated('x', 20000));

        Assert.assertTrue("SQLITE_FULL must be reported", KeyValueStore.isSqliteFullReported());
        Assert.assertEquals("stable", store.get(TestKey.ALPHA));
    }

    private void fillDatabaseUntilFull() throws SQLException {
        int pageCount;
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA page_count")) {
            resultSet.next();
            pageCount = resultSet.getInt(1);
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA max_page_count=" + (pageCount + 1));
        }

        String chunk = repeated('0', 500);
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO kv_test (key,value) VALUES(?,?)")) {
            for (int i = 0; i < 1000; i++) {
                statement.setString(1, "filler-" + i);
                statement.setString(2, chunk);
                try {
                    statement.executeUpdate();
                } catch (SQLException expected) {
                    Assert.assertTrue("expected SQLITE_FULL but got: " + expected.getMessage(),
                            expected.getMessage().contains("SQLITE_FULL"));
                    return;
                }
            }
        }
        Assert.fail("The database never reached SQLITE_FULL");
    }

    private void insertRaw(String key, String value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO kv_test (key,value) VALUES(?,?)")) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.executeUpdate();
        }
    }

    private String readRaw(String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT value FROM kv_test WHERE key=?")) {
            statement.setString(1, key);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString(1) : null;
            }
        }
    }

    private int countRows(String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM kv_test WHERE key=?")) {
            statement.setString(1, key);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private static String repeated(char value, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }

    private enum TestKey implements KeyValueDefault {
        ALPHA("alpha", "default-alpha"),
        BETA("beta", "default-beta"),
        CUSTOM_AUDIO("custom_audio", "default-audio");

        private final String name;
        private final String defaultValue;

        TestKey(String name, String defaultValue) {
            this.name = name;
            this.defaultValue = defaultValue;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getDefaultValue() {
            return defaultValue;
        }
    }

    private static final class TestStore extends KeyValueStore<TestKey> {
        private TestStore() {
            super("kv_test", TestKey.class);
        }

        @Override
        protected List<TestKey> getKeysThatDoNotAllowedToHaveEmptyValues() {
            return Collections.singletonList(TestKey.CUSTOM_AUDIO);
        }
    }
}
