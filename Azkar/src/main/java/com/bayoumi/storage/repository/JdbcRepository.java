package com.bayoumi.storage.repository;

import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.SqliteTransaction;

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
            DatabaseManager.ensureConnectionUsable(con, connectionLabel);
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
        return SqliteTransaction.run(requireConnection(), connectionLabel, action::apply);
    }

    protected void inTransaction(SqlConsumer<Connection> action) throws SQLException {
        inTransaction(con -> {
            action.accept(con);
            return null;
        });
    }
}
