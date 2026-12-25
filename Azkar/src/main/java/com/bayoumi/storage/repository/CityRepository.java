package com.bayoumi.storage.repository;

import com.bayoumi.models.location.City;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class CityRepository {

    private final Supplier<Connection> connectionSupplier;

    public CityRepository(Supplier<Connection> connectionSupplier) {
        this.connectionSupplier = connectionSupplier;
    }

    public List<City> findByCountry(String countryCode) throws SQLException {
        final List<City> cities = new ArrayList<>();
        final String sql = "SELECT country, city, Ar_Name, latitude, longitude, time_zone FROM cityd WHERE country = ? GROUP BY city";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql)) {
            statement.setString(1, countryCode);
            try (ResultSet res = statement.executeQuery()) {
                while (res.next()) {
                    cities.add(mapCity(res));
                }
            }
        }
        return cities;
    }

    public City findByEnglishNameAndCountry(String englishName, String countryCode) throws SQLException {
        final String sql = "SELECT country, city, Ar_Name, latitude, longitude, time_zone FROM cityd WHERE city = ? AND country = ?";
        try (PreparedStatement statement = requireConnection().prepareStatement(sql)) {
            statement.setString(1, englishName);
            statement.setString(2, countryCode);
            try (ResultSet res = statement.executeQuery()) {
                if (res.next()) {
                    return mapCity(res);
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

    private static City mapCity(ResultSet res) throws SQLException {
        return new City(
                res.getString("country"),
                res.getString("city"),
                res.getString("Ar_Name"),
                res.getDouble("latitude"),
                res.getDouble("longitude"),
                res.getDouble("time_zone")
        );
    }
}
