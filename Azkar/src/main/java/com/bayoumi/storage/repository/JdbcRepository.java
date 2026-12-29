package com.bayoumi.storage.repository;

import com.bayoumi.storage.DatabaseManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

abstract class JdbcRepository {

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
        DatabaseManager.ensureConnectionUsable(con, connectionLabel);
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
            boolean startedTransaction = beginIfAutoCommit(con);
            boolean committed = false;
            boolean rollbackSucceeded = false;
            Throwable primaryException = null;

            try {
                R result = action.apply(con);
                if (startedTransaction) {
                    con.commit();
                    committed = true;
                }
                return result;
            } catch (Throwable ex) {
                primaryException = ex;
                if (startedTransaction) {
                    rollbackSucceeded = rollbackQuietly(con, ex);
                }
                rethrow(ex);
                return null; // unreachable
            } finally {
                if (startedTransaction && (committed || rollbackSucceeded)) {
                    restoreAutoCommit(con, primaryException);
                }
            }
        }
    }

    private static boolean beginIfAutoCommit(Connection con) throws SQLException {
        if (!con.getAutoCommit()) {
            return false;
        }
        try {
            con.setAutoCommit(false);
            return true;
        } catch (Throwable startEx) {
            DatabaseManager.markConnectionCompromised(con);
            rethrow(startEx);
            return false; // unreachable
        }
    }

    private static boolean rollbackQuietly(Connection con, Throwable primaryException) {
        try {
            con.rollback();
            return true;
        } catch (Throwable rollbackEx) {
            DatabaseManager.markConnectionCompromised(con);
            primaryException.addSuppressed(rollbackEx);
            return false;
        }
    }

    private static void restoreAutoCommit(Connection con, Throwable primaryException) throws SQLException {
        try {
            con.setAutoCommit(true);
        } catch (Throwable restoreEx) {
            DatabaseManager.markConnectionCompromised(con);
            if (primaryException != null) {
                primaryException.addSuppressed(restoreEx);
            } else {
                rethrow(restoreEx);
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
