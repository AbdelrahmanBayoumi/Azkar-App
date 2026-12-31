package com.bayoumi.storage;

import com.bayoumi.util.Logger;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Shared hardened SQLite transaction runner that prevents implicit commits after rollback failure
 * and marks connections with uncertain transaction state as compromised.
 */
public final class SqliteTransaction {

    @FunctionalInterface
    public interface SqlFunction<T, R> {
        R apply(T value) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlConsumer<T> {
        void accept(T value) throws SQLException;
    }

    private SqliteTransaction() {
    }

    public static <R> R run(Connection con, String connectionLabel, SqlFunction<Connection, R> action) throws SQLException {
        if (con == null) {
            throw new SQLException(connectionLabel + " connection is not initialized");
        }
        synchronized (con) {
            DatabaseManager.ensureConnectionUsable(con, connectionLabel);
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

    public static void run(Connection con, String connectionLabel, SqlConsumer<Connection> action) throws SQLException {
        run(con, connectionLabel, c -> {
            action.accept(c);
            return null;
        });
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

    public static void closeQuietly(Connection con, String context) {
        if (con == null) {
            return;
        }
        synchronized (con) {
            try {
                if (!con.isClosed()) {
                    con.close();
                }
            } catch (SQLException ex) {
                Logger.error("Failed to close database connection", ex, context);
            }
        }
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
