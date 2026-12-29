package com.bayoumi.storage.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

abstract class JdbcRepository {

    private static final Set<Connection> COMPROMISED_CONNECTIONS =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    @FunctionalInterface
    protected interface SqlFunction<T, R> {
        R apply(T value) throws SQLException;
    }

    @FunctionalInterface
    protected interface SqlConsumer<T> {
        void accept(T value) throws SQLException;
    }

    private final Supplier<Connection> connectionSupplier;
    private final String connectionLabel;

    protected JdbcRepository(Supplier<Connection> connectionSupplier, String connectionLabel) {
        this.connectionSupplier = connectionSupplier;
        this.connectionLabel = connectionLabel;
    }

    protected Connection requireConnection() throws SQLException {
        Connection con = connectionSupplier.get();
        if (con == null) {
            throw new SQLException(connectionLabel + " connection is not initialized");
        }
        return con;
    }

    private void ensureUsable(Connection con) throws SQLException {
        if (COMPROMISED_CONNECTIONS.contains(con)) {
            throw new SQLException(connectionLabel + " connection has an uncertain transaction state and must be recreated");
        }
    }

    protected <R> R withConnection(SqlFunction<Connection, R> action) throws SQLException {
        Connection con = requireConnection();
        synchronized (con) {
            ensureUsable(con);
            return action.apply(con);
        }
    }

    protected void withConnection(SqlConsumer<Connection> action) throws SQLException {
        withConnection(con -> {
            action.accept(con);
            return null;
        });
    }

    protected <R> R inTransaction(SqlFunction<Connection, R> action) throws SQLException {
        Connection con = requireConnection();
        synchronized (con) {
            ensureUsable(con);
            boolean previousAutoCommit = con.getAutoCommit();
            boolean startedTransaction = false;
            boolean committed = false;
            boolean rollbackSucceeded = false;
            Throwable primaryException = null;

            try {
                if (previousAutoCommit) {
                    try {
                        con.setAutoCommit(false);
                    } catch (Throwable startEx) {
                        COMPROMISED_CONNECTIONS.add(con);
                        throw startEx;
                    }
                    startedTransaction = true;
                }

                R result = action.apply(con);
                if (startedTransaction) {
                    con.commit();
                    committed = true;
                }
                return result;
            } catch (Throwable ex) {
                primaryException = ex;
                if (startedTransaction) {
                    try {
                        con.rollback();
                        rollbackSucceeded = true;
                    } catch (Throwable rollbackEx) {
                        COMPROMISED_CONNECTIONS.add(con);
                        ex.addSuppressed(rollbackEx);
                    }
                }
                rethrow(ex);
                return null; // unreachable
            } finally {
                if (startedTransaction && (committed || rollbackSucceeded)) {
                    try {
                        con.setAutoCommit(true);
                    } catch (Throwable restoreEx) {
                        COMPROMISED_CONNECTIONS.add(con);
                        if (primaryException != null) {
                            primaryException.addSuppressed(restoreEx);
                        } else {
                            rethrow(restoreEx);
                        }
                    }
                }
            }
        }
    }

    protected void inTransaction(SqlConsumer<Connection> action) throws SQLException {
        inTransaction(con -> {
            action.accept(con);
            return null;
        });
    }

    private static void rethrow(Throwable ex) throws SQLException {
        if (ex instanceof SQLException) {
            throw (SQLException) ex;
        }
        if (ex instanceof RuntimeException) {
            throw (RuntimeException) ex;
        }
        if (ex instanceof Error) {
            throw (Error) ex;
        }
        throw new SQLException(ex);
    }
}
