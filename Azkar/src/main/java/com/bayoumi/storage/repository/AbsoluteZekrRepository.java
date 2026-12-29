package com.bayoumi.storage.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class AbsoluteZekrRepository extends JdbcRepository {

    public AbsoluteZekrRepository(Supplier<Connection> connectionSupplier) {
        super(connectionSupplier, "Database");
    }

    public List<AbsoluteZekrRecord> findAll() throws SQLException {
        final String sql = "SELECT id, text FROM absolute_zekr";
        return withConnection(con -> {
            final List<AbsoluteZekrRecord> records = new ArrayList<>();
            try (PreparedStatement statement = con.prepareStatement(sql);
                 ResultSet res = statement.executeQuery()) {
                while (res.next()) {
                    records.add(new AbsoluteZekrRecord(res.getInt("id"), res.getString("text")));
                }
            }
            return records;
        });
    }

    public void insert(String text) throws SQLException {
        final String sql = "INSERT INTO absolute_zekr (TEXT) VALUES(?)";
        withConnection(con -> {
            try (PreparedStatement statement = con.prepareStatement(sql)) {
                statement.setString(1, text);
                statement.executeUpdate();
            }
        });
    }

    public void updateText(int id, String text) throws SQLException {
        final String sql = "UPDATE absolute_zekr SET text = ? WHERE id = ?";
        withConnection(con -> {
            try (PreparedStatement statement = con.prepareStatement(sql)) {
                statement.setString(1, text);
                statement.setInt(2, id);
                statement.executeUpdate();
            }
        });
    }

    public void deleteById(int id) throws SQLException {
        final String sql = "DELETE FROM absolute_zekr WHERE id = ?";
        withConnection(con -> {
            try (PreparedStatement statement = con.prepareStatement(sql)) {
                statement.setInt(1, id);
                statement.executeUpdate();
            }
        });
    }

    public void deleteAll() throws SQLException {
        withConnection(AbsoluteZekrRepository::deleteAllInConnection);
    }

    public void restoreDefaults() throws SQLException {
        withConnection(con -> {
            deleteAllInConnection(con);
            try (PreparedStatement insertStatement = con.prepareStatement("INSERT INTO absolute_zekr SELECT * FROM absolute_zekr_default;")) {
                insertStatement.executeUpdate();
            }
        });
    }

    private static void deleteAllInConnection(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM absolute_zekr;")) {
            statement.executeUpdate();
        }
    }
}
