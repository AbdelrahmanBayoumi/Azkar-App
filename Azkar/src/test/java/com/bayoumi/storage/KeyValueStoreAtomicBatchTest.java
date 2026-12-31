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
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class KeyValueStoreAtomicBatchTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private Connection rawConnection;
    private DatabaseManager originalInstance;
    private Connection originalConnection;
    private boolean swapped;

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
        if (rawConnection != null && !rawConnection.isClosed()) {
            rawConnection.close();
        }
    }

    @Test
    public void setAllOrThrowRollsBackEntireBatchOnFailure() throws Exception {
        File dbFile = new File(tempFolder.getRoot(), "kv_batch.db");
        rawConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());

        Field instanceField = DatabaseManager.class.getDeclaredField("databaseManager");
        instanceField.setAccessible(true);
        originalInstance = (DatabaseManager) instanceField.get(null);
        originalConnection = originalInstance != null ? originalInstance.con : null;

        Constructor<DatabaseManager> ctor = DatabaseManager.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        DatabaseManager fakeManager = ctor.newInstance();
        fakeManager.con = rawConnection;
        instanceField.set(null, fakeManager);
        swapped = true;

        KeyValueStoreResourceTest.TestKeyValueStore store = new KeyValueStoreResourceTest.TestKeyValueStore();
        store.set(KeyValueStoreResourceTest.TestKey.ALPHA, "oldA");
        store.set(KeyValueStoreResourceTest.TestKey.BETA, "oldB");

        try (Statement stmt = rawConnection.createStatement()) {
            stmt.execute("CREATE TRIGGER fail_beta BEFORE UPDATE ON test_kv_store WHEN NEW.key = 'beta' BEGIN SELECT RAISE(ABORT, 'simulated beta failure'); END;");
        }

        Map<KeyValueStoreResourceTest.TestKey, String> batch = new EnumMap<>(KeyValueStoreResourceTest.TestKey.class);
        batch.put(KeyValueStoreResourceTest.TestKey.ALPHA, "newA");
        batch.put(KeyValueStoreResourceTest.TestKey.BETA, "newB");

        try {
            store.setAllOrThrow(batch);
            fail("Expected SQLException when second key fails");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("simulated beta failure"));
        }

        assertTrue("autoCommit must be restored after rollback", rawConnection.getAutoCommit());
        assertEquals("oldA", store.get(KeyValueStoreResourceTest.TestKey.ALPHA));
        assertEquals("oldB", store.get(KeyValueStoreResourceTest.TestKey.BETA));
    }
}
