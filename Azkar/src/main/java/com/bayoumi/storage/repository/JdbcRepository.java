package com.bayoumi.storage.repository;

import com.bayoumi.util.Logger;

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

    protected <R> R withConnection(SqlFunction<Connection, R> action) throws SQLException {
        Connection con = requireConnection();
        synchronized (con) {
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
            boolean previousAutoCommit = con.getAutoCommit();
            if (previousAutoCommit) {
                con.setAutoCommit(false);
            }
            try {
                R result = action.apply(con);
                if (previousAutoCommit) {
                    con.commit();
                }
                return result;
            } catch (Throwable ex) {
                if (previousAutoCommit) {
                    try {
                        con.rollback();
                    } catch (SQLException rollbackEx) {
                        ex.addSuppressed(rollbackEx);
                    }
                }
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
            } finally {
                if (previousAutoCommit) {
                    try {
                        con.setAutoCommit(true);
                    } catch (SQLException restoreEx) {
                        Logger.error("Failed to restore autoCommit", restoreEx, getClass().getName() + ".inTransaction()");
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
}
