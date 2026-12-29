package com.bayoumi.storage.repository;

import com.bayoumi.models.settings.PrayerTimeSettings.Method;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class PrayerMethodRepository extends JdbcRepository {

    public PrayerMethodRepository(Supplier<Connection> connectionSupplier) {
        super(connectionSupplier, "Database");
    }

    public Method findByValue(String value) throws SQLException {
        final String sql = "SELECT id, arabic_name, english_name, value FROM prayertimes_methods WHERE value = ?";
        return withConnection(con -> {
            try (PreparedStatement statement = con.prepareStatement(sql)) {
                statement.setString(1, value);
                try (ResultSet res = statement.executeQuery()) {
                    if (res.next()) {
                        return mapMethod(res);
                    }
                }
            }
            return null;
        });
    }

    public Method findById(int id) throws SQLException {
        final String sql = "SELECT id, arabic_name, english_name, value FROM prayertimes_methods WHERE id = ?";
        return withConnection(con -> {
            try (PreparedStatement statement = con.prepareStatement(sql)) {
                statement.setInt(1, id);
                try (ResultSet res = statement.executeQuery()) {
                    if (res.next()) {
                        return mapMethod(res);
                    }
                }
            }
            return null;
        });
    }

    public List<Method> findAllWithValue() throws SQLException {
        final String sql = "SELECT id, arabic_name, english_name, value FROM prayertimes_methods WHERE value IS NOT NULL";
        return withConnection(con -> {
            final List<Method> methods = new ArrayList<>();
            try (PreparedStatement statement = con.prepareStatement(sql);
                 ResultSet res = statement.executeQuery()) {
                while (res.next()) {
                    methods.add(mapMethod(res));
                }
            }
            return methods;
        });
    }

    private static Method mapMethod(ResultSet res) throws SQLException {
        return new Method(
                res.getInt("id"),
                res.getString("arabic_name"),
                res.getString("english_name"),
                res.getString("value")
        );
    }
}
