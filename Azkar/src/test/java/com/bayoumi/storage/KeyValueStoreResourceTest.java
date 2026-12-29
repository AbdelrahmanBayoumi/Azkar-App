package com.bayoumi.storage;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class KeyValueStoreResourceTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private Connection originalConnection;
    private Connection rawConnection;
    private DatabaseManager originalInstance;
    private boolean swapped;

    enum TestKey implements KeyValueDefault {
        ALPHA("alpha", "defaultA"),
        BETA("beta", "fallbackB");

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
        protected List<TestKey> getKeysAllowedToHaveEmptyValues() {
            return Collections.emptyList();
        }
    }

    private static Connection trackingConnection(Connection delegate, AtomicInteger openStatements, AtomicInteger openResultSets) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    Object res = method.invoke(delegate, args);
                    if ("prepareStatement".equals(method.getName()) && res instanceof PreparedStatement) {
                        openStatements.incrementAndGet();
                        PreparedStatement ps = (PreparedStatement) res;
                        return Proxy.newProxyInstance(
                                PreparedStatement.class.getClassLoader(),
                                new Class<?>[]{PreparedStatement.class},
                                (pProxy, pMethod, pArgs) -> {
                                    if ("executeUpdate".equals(pMethod.getName())) {
                                        assertEquals("Read ResultSet must be closed before executeUpdate", 0, openResultSets.get());
                                    }
                                    Object pRes = pMethod.invoke(ps, pArgs);
                                    if ("executeQuery".equals(pMethod.getName()) && pRes instanceof ResultSet) {
                                        openResultSets.incrementAndGet();
                                        ResultSet rs = (ResultSet) pRes;
                                        return Proxy.newProxyInstance(
                                                ResultSet.class.getClassLoader(),
                                                new Class<?>[]{ResultSet.class},
                                                (rProxy, rMethod, rArgs) -> {
                                                    if ("close".equals(rMethod.getName())) {
                                                        openResultSets.decrementAndGet();
                                                    }
                                                    return rMethod.invoke(rs, rArgs);
                                                }
                                        );
                                    }
                                    if ("close".equals(pMethod.getName())) {
                                        openStatements.decrementAndGet();
                                    }
                                    return pRes;
                                }
                        );
                    }
                    return res;
                }
        );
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
        if (rawConnection != null && !rawConnection.isClosed()) {
            rawConnection.close();
        }
    }

    @Test
    public void keyValueStore_closesAllStatementsAndResultSets() throws Exception {
        File dbFile = new File(tempFolder.getRoot(), "kv_test.db");
        rawConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        AtomicInteger openStatements = new AtomicInteger();
        AtomicInteger openResultSets = new AtomicInteger();
        Connection tracked = trackingConnection(rawConnection, openStatements, openResultSets);

        Field instanceField = DatabaseManager.class.getDeclaredField("databaseManager");
        instanceField.setAccessible(true);
        originalInstance = (DatabaseManager) instanceField.get(null);
        originalConnection = originalInstance != null ? originalInstance.con : null;

        Constructor<DatabaseManager> ctor = DatabaseManager.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        DatabaseManager fakeManager = ctor.newInstance();
        fakeManager.con = tracked;
        instanceField.set(null, fakeManager);
        swapped = true;

        TestKeyValueStore store = new TestKeyValueStore();
        assertEquals(0, openStatements.get());
        assertEquals(0, openResultSets.get());

        assertEquals("defaultA", store.get(TestKey.ALPHA));
        assertEquals(0, openStatements.get());
        assertEquals(0, openResultSets.get());

        store.set(TestKey.BETA, "");
        assertEquals("fallbackB", store.get(TestKey.BETA));
        assertEquals(0, openStatements.get());
        assertEquals(0, openResultSets.get());

        for (int i = 0; i < 10; i++) {
            store.set(TestKey.ALPHA, "val-" + i);
            assertEquals("val-" + i, store.get(TestKey.ALPHA));
            Map<String, String> all = store.getAll("pref.");
            assertEquals("val-" + i, all.get("pref.alpha"));
            Map<TestKey, String> allValues = store.getAllValues();
            assertEquals("val-" + i, allValues.get(TestKey.ALPHA));
            assertEquals(0, openStatements.get());
            assertEquals(0, openResultSets.get());
        }

        try (Statement stmt = rawConnection.createStatement()) {
            stmt.execute("DROP TABLE test_kv_store");
        }
    }

    @Test
    public void keyValueStore_rejectsCompromisedConnection() throws Exception {
        File dbFile = new File(tempFolder.getRoot(), "kv_compromised.db");
        rawConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        AtomicInteger openStatements = new AtomicInteger();
        AtomicInteger openResultSets = new AtomicInteger();
        Connection tracked = trackingConnection(rawConnection, openStatements, openResultSets);

        Field instanceField = DatabaseManager.class.getDeclaredField("databaseManager");
        instanceField.setAccessible(true);
        originalInstance = (DatabaseManager) instanceField.get(null);
        originalConnection = originalInstance != null ? originalInstance.con : null;

        Constructor<DatabaseManager> ctor = DatabaseManager.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        DatabaseManager fakeManager = ctor.newInstance();
        fakeManager.con = tracked;
        instanceField.set(null, fakeManager);
        swapped = true;

        TestKeyValueStore store = new TestKeyValueStore();
        store.set(TestKey.ALPHA, "before");
        assertEquals("before", store.get(TestKey.ALPHA));

        DatabaseManager.markConnectionCompromised(tracked);

        // Writes must be blocked before touching the compromised connection.
        store.set(TestKey.ALPHA, "after");
        try (PreparedStatement ps = rawConnection.prepareStatement("SELECT value FROM test_kv_store WHERE key = ?")) {
            ps.setString(1, TestKey.ALPHA.getName());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                assertEquals("before", rs.getString("value"));
            }
        }

        try {
            store.getAllOrThrow("");
            fail("Expected SQLException on compromised connection");
        } catch (java.sql.SQLException expected) {
            // Expected
        }
    }

    @Test
    public void keyValueStore_invokesHandleWriteErrorWithoutHoldingConnectionLock() throws Exception {
        File dbFile = new File(tempFolder.getRoot(), "kv_lock_order.db");
        rawConnection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        AtomicBoolean failExecuteUpdate = new AtomicBoolean(false);
        Connection failing = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    Object res = method.invoke(rawConnection, args);
                    if ("prepareStatement".equals(method.getName()) && res instanceof PreparedStatement) {
                        PreparedStatement ps = (PreparedStatement) res;
                        return Proxy.newProxyInstance(
                                PreparedStatement.class.getClassLoader(),
                                new Class<?>[]{PreparedStatement.class},
                                (pProxy, pMethod, pArgs) -> {
                                    if ("executeUpdate".equals(pMethod.getName()) && failExecuteUpdate.get()) {
                                        throw new SQLException("[SQLITE_FULL] database or disk is full");
                                    }
                                    return pMethod.invoke(ps, pArgs);
                                }
                        );
                    }
                    return res;
                }
        );

        Field instanceField = DatabaseManager.class.getDeclaredField("databaseManager");
        instanceField.setAccessible(true);
        originalInstance = (DatabaseManager) instanceField.get(null);
        originalConnection = originalInstance != null ? originalInstance.con : null;

        Constructor<DatabaseManager> ctor = DatabaseManager.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        DatabaseManager fakeManager = ctor.newInstance();
        fakeManager.con = failing;
        instanceField.set(null, fakeManager);
        swapped = true;

        AtomicBoolean errorHandled = new AtomicBoolean(false);
        AtomicBoolean heldLockDuringError = new AtomicBoolean(false);
        AtomicReference<String> capturedOp = new AtomicReference<>();
        TestKeyValueStore store = new TestKeyValueStore() {
            @Override
            protected void handleWriteError(String op, Exception ex) {
                errorHandled.set(true);
                heldLockDuringError.set(Thread.holdsLock(failing));
                capturedOp.set(op);
            }
        };

        failExecuteUpdate.set(true);
        store.set(TestKey.ALPHA, "value");
        assertTrue("handleWriteError must run on set() failure", errorHandled.get());
        assertFalse("handleWriteError must not hold connection monitor during set()", heldLockDuringError.get());
        assertEquals("insert", capturedOp.get());

        errorHandled.set(false);
        heldLockDuringError.set(false);
        capturedOp.set(null);
        assertEquals("defaultA", store.get(TestKey.ALPHA));
        assertTrue("handleWriteError must run on get() default-insert failure", errorHandled.get());
        assertFalse("handleWriteError must not hold connection monitor during get()", heldLockDuringError.get());
        assertEquals("insert", capturedOp.get());
    }
}
