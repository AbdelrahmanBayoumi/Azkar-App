package com.bayoumi.storage.repository;

import com.bayoumi.models.location.Country;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class CountryRepository {

    private final Supplier<Connection> connectionSupplier;

    public CountryRepository(Supplier<Connection> connectionSupplier) {
        this.connectionSupplier = connectionSupplier;
    }

    public List<Country> findAll(String locale) throws SQLException {
        final List<Country> countries = new ArrayList<>();
        final String sql = "ar".equals(locale)
                ? "SELECT Code, En_Name, Ar_Name, dls FROM Countries ORDER BY Ar_Name ASC"
                : "SELECT Code, En_Name, Ar_Name, dls FROM Countries ORDER BY En_Name ASC";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql);
             ResultSet res = statement.executeQuery()) {
            while (res.next()) {
                countries.add(mapCountry(res));
            }
        }
        return countries;
    }

    public Country findByCodeOrName(String input) throws SQLException {
        if (input == null) {
            return null;
        }
        final boolean searchByName = input.length() > 2;
        final String sql = searchByName
                ? "SELECT Code, En_Name, Ar_Name, dls FROM Countries WHERE Code = ? OR En_Name LIKE ?"
                : "SELECT Code, En_Name, Ar_Name, dls FROM Countries WHERE Code = ?";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql)) {
            statement.setString(1, input);
            if (searchByName) {
                statement.setString(2, "%" + input + "%");
            }
            try (ResultSet res = statement.executeQuery()) {
                if (res.next()) {
                    return mapCountry(res);
                }
            }
        }
        return null;
    }

    public String findDisplayNameByCode(String code) throws SQLException {
        final String sql = "SELECT En_Name, Ar_Name FROM Countries WHERE Code = ?";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql)) {
            statement.setString(1, code);
            try (ResultSet res = statement.executeQuery()) {
                if (res.next()) {
                    String arabicName = res.getString("Ar_Name");
                    if (arabicName == null || arabicName.isEmpty()) {
                        return res.getString("En_Name");
                    }
                    return arabicName;
                }
            }
        }
        return null;
    }

    private Connection requireConnection() throws SQLException {
        Connection con = connectionSupplier.get();
        if (con == null) {
            throw new SQLException("Locations database connection is not initialized");
        }
        return con;
    }

    private static Country mapCountry(ResultSet res) throws SQLException {
        return new Country(
                res.getString("Code"),
                res.getString("En_Name"),
                res.getString("Ar_Name"),
                res.getInt("dls") == 1
        );
    }
}
