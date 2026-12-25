package com.bayoumi.storage.repository;

import com.bayoumi.models.settings.PrayerTimeSettings.Method;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class PrayerMethodRepository {

    private final Supplier<Connection> connectionSupplier;

    public PrayerMethodRepository(Supplier<Connection> connectionSupplier) {
        this.connectionSupplier = connectionSupplier;
    }

    public Method findByValue(String value) throws SQLException {
        final String sql = "SELECT * FROM prayertimes_methods WHERE value = ?";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet res = statement.executeQuery()) {
                if (res.next()) {
                    return mapMethod(res);
                }
            }
        }
        return null;
    }

    public Method findById(int id) throws SQLException {
        final String sql = "SELECT * FROM prayertimes_methods WHERE id = ?";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet res = statement.executeQuery()) {
                if (res.next()) {
                    return mapMethod(res);
                }
            }
        }
        return null;
    }

    public List<Method> findAllWithValue() throws SQLException {
        final List<Method> methods = new ArrayList<>();
        final String sql = "SELECT * FROM prayertimes_methods WHERE value IS NOT NULL";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql);
             ResultSet res = statement.executeQuery()) {
            while (res.next()) {
                methods.add(mapMethod(res));
            }
        }
        return methods;
    }

    private Connection requireConnection() throws SQLException {
        Connection con = connectionSupplier.get();
        if (con == null) {
            throw new SQLException("Database connection is not initialized");
        }
        return con;
    }

    private static Method mapMethod(ResultSet res) throws SQLException {
        return new Method(res.getInt(1), res.getString(2), res.getString(3), res.getString(4));
    }
}
