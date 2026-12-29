package com.bayoumi.storage.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.Supplier;

public class ProgramCharacteristicsRepository extends JdbcRepository {

    public ProgramCharacteristicsRepository(Supplier<Connection> connectionSupplier) {
        super(connectionSupplier, "Database");
    }

    public String readId() throws SQLException {
        final String sql = "SELECT ID FROM program_characteristics";
        return withConnection(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet res = ps.executeQuery()) {
                if (res.next()) {
                    final String id = res.getString("ID");
                    if (id != null && !id.isEmpty()) {
                        return id;
                    }
                }
            }
            return "";
        });
    }

    public void updateId(String id) throws SQLException {
        final String sql = "UPDATE program_characteristics SET ID = ?";
        withConnection(con -> {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        });
    }
}
