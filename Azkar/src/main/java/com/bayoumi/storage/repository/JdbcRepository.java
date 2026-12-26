package com.bayoumi.storage.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

abstract class JdbcRepository {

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
}
