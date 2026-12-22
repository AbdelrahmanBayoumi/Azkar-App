package com.bayoumi.storage;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class KeyValueStoreResourceTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private Connection originalConnection;
    private Connection testConnection;
    private DatabaseManager originalInstance;
    private boolean swapped;

    enum TestKey implements KeyValueDefault {
        ALPHA("alpha", "defaultA"),
        BETA("beta", "");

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

    static class TestKeyValueStore extends KeyValueStore<TestKey> {
        TestKeyValueStore() {
            super("test_kv_store", TestKey.class);
        }

        @Override
        protected List<TestKey> getKeysThatDoNotAllowedToHaveEmptyValues() {
            return Collections.emptyList();
        }
    }

    @After
    public void tearDown() throws Exception {
        if (swapped) {
            Field instanceField = DatabaseManager.class.getDeclaredField("databaseManager");
            instanceField.setAccessible(true);
            instanceField.set(null, originalInstance);
            if (originalInstance != null) {
                originalInstance.con = originalConnection;
            }
        }
        if (testConnection != null && !testConnection.isClosed()) {
            testConnection.close();
        }
    }

    @Test
    public void keyValueStore_readsWritesAndGetsAllWithoutLeakingCursors() throws Exception {
        File dbFile = new File(tempFolder.getRoot(), "kv_test.db");
        testConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());

        Field instanceField = DatabaseManager.class.getDeclaredField("databaseManager");
        instanceField.setAccessible(true);
        originalInstance = (DatabaseManager) instanceField.get(null);
        originalConnection = originalInstance != null ? originalInstance.con : null;

        Constructor<DatabaseManager> ctor = DatabaseManager.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        DatabaseManager fakeManager = ctor.newInstance();
        fakeManager.con = testConnection;
        instanceField.set(null, fakeManager);
        swapped = true;

        TestKeyValueStore store = new TestKeyValueStore();
        assertEquals("defaultA", store.get(TestKey.ALPHA));
        for (int i = 0; i < 20; i++) {
            store.set(TestKey.ALPHA, "val-" + i);
            assertEquals("val-" + i, store.get(TestKey.ALPHA));
            Map<String, String> all = store.getAll("pref.");
            assertEquals("val-" + i, all.get("pref.alpha"));
            Map<TestKey, String> allValues = store.getAllValues();
            assertEquals("val-" + i, allValues.get(TestKey.ALPHA));
        }
    }
}
