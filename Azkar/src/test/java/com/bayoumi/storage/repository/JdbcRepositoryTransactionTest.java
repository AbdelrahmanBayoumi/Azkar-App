package com.bayoumi.storage.repository;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JdbcRepositoryTransactionTest {

    private static class TestRepository extends JdbcRepository {
        TestRepository(Connection connection) {
            super(() -> connection, "TestDB");
        }

        void runInTransaction(SqlConsumer<Connection> action) throws SQLException {
            inTransaction(action);
        }

        void runWithConnection(SqlConsumer<Connection> action) throws SQLException {
            withConnection(action);
        }
    }

    private static Connection proxyConnection(
            AtomicBoolean autoCommit,
            boolean failBegin,
            boolean failRollback,
            boolean failRestoreAutoCommit,
            AtomicInteger setAutoCommitTrueCalls,
            AtomicInteger actionCalls) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("getAutoCommit".equals(name)) {
                        return autoCommit.get();
                    }
                    if ("setAutoCommit".equals(name)) {
                        boolean value = (Boolean) args[0];
                        if (!value && failBegin) {
                            // Mirror sqlite-jdbc 3.42.0.0: flag flips before BEGIN throws.
                            autoCommit.set(false);
                            throw new SQLException("simulated BEGIN failure");
                        }
                        if (value) {
                            setAutoCommitTrueCalls.incrementAndGet();
                            if (failRestoreAutoCommit) {
                                throw new SQLException("simulated autoCommit restore failure");
                            }
                        }
                        autoCommit.set(value);
                        return null;
                    }
                    if ("commit".equals(name)) {
                        return null;
                    }
                    if ("rollback".equals(name)) {
                        if (failRollback) {
                            throw new SQLException("simulated rollback failure");
                        }
                        return null;
                    }
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    return null;
                }
        );
    }

    @Test
    public void failedBeginMarksConnectionUnusableAndSkipsAction() {
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        AtomicInteger restoreCalls = new AtomicInteger();
        AtomicInteger actionCalls = new AtomicInteger();
        Connection con = proxyConnection(autoCommit, true, false, false, restoreCalls, actionCalls);
        TestRepository repo = new TestRepository(con);

        try {
            repo.runInTransaction(c -> actionCalls.incrementAndGet());
            fail("Expected SQLException on BEGIN failure");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("BEGIN failure"));
        }

        assertEquals(0, actionCalls.get());
        assertEquals(0, restoreCalls.get());

        // Subsequent calls must reject the compromised connection.
        try {
            repo.runInTransaction(c -> actionCalls.incrementAndGet());
            fail("Expected SQLException when reusing compromised connection");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("uncertain transaction state"));
        }

        try {
            repo.runWithConnection(c -> actionCalls.incrementAndGet());
            fail("Expected SQLException on withConnection for compromised connection");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("uncertain transaction state"));
        }
    }

    @Test
    public void failedRollbackSkipsAutoCommitRestoreAndMarksConnectionUnusable() {
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        AtomicInteger restoreCalls = new AtomicInteger();
        AtomicInteger actionCalls = new AtomicInteger();
        Connection con = proxyConnection(autoCommit, false, true, false, restoreCalls, actionCalls);
        TestRepository repo = new TestRepository(con);

        try {
            repo.runInTransaction(c -> {
                actionCalls.incrementAndGet();
                throw new SQLException("action failed");
            });
            fail("Expected SQLException");
        } catch (SQLException expected) {
            assertEquals("action failed", expected.getMessage());
            assertEquals(1, expected.getSuppressed().length);
            assertTrue(expected.getSuppressed()[0].getMessage().contains("rollback failure"));
        }

        assertEquals(1, actionCalls.get());
        assertEquals("Must not call setAutoCommit(true) after failed rollback", 0, restoreCalls.get());
        assertFalse(autoCommit.get());

        try {
            repo.runInTransaction(c -> {
            });
            fail("Expected SQLException when reusing connection after failed rollback");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("uncertain transaction state"));
        }
    }

    @Test
    public void restoreAutoCommitFailureAfterCommitIsPropagatedAndMarksConnectionUnusable() {
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        AtomicInteger restoreCalls = new AtomicInteger();
        AtomicInteger actionCalls = new AtomicInteger();
        Connection con = proxyConnection(autoCommit, false, false, true, restoreCalls, actionCalls);
        TestRepository repo = new TestRepository(con);

        try {
            repo.runInTransaction(c -> actionCalls.incrementAndGet());
            fail("Expected SQLException when autoCommit restore fails");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("autoCommit restore failure"));
        }

        assertEquals(1, actionCalls.get());
        assertEquals(1, restoreCalls.get());

        try {
            repo.runInTransaction(c -> {
            });
            fail("Expected SQLException when reusing connection after failed restore");
        } catch (SQLException expected) {
            assertTrue(expected.getMessage().contains("uncertain transaction state"));
        }
    }

    @Test
    public void restoreAutoCommitFailureAfterSuccessfulRollbackIsAttachedAsSuppressed() {
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        AtomicInteger restoreCalls = new AtomicInteger();
        AtomicInteger actionCalls = new AtomicInteger();
        Connection con = proxyConnection(autoCommit, false, false, true, restoreCalls, actionCalls);
        TestRepository repo = new TestRepository(con);

        try {
            repo.runInTransaction(c -> {
                actionCalls.incrementAndGet();
                throw new SQLException("primary failure");
            });
            fail("Expected primary SQLException");
        } catch (SQLException expected) {
            assertEquals("primary failure", expected.getMessage());
            assertEquals(1, expected.getSuppressed().length);
            assertTrue(expected.getSuppressed()[0].getMessage().contains("autoCommit restore failure"));
        }

        assertEquals(1, restoreCalls.get());
    }
}
