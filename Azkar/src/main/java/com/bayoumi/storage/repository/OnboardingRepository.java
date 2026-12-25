package com.bayoumi.storage.repository;

import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.util.Logger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.Supplier;

public class OnboardingRepository {

    private final Supplier<Connection> connectionSupplier;

    public OnboardingRepository(Supplier<Connection> connectionSupplier) {
        this.connectionSupplier = connectionSupplier;
    }

    public boolean readIsFirstTimeOpened() throws SQLException {
        final String sql = "SELECT isFirstTimeOpened FROM onboarding";
        try (PreparedStatement ps = connectionSupplier.get().prepareStatement(sql);
             ResultSet res = ps.executeQuery()) {
            if (res.next()) {
                return res.getInt("isFirstTimeOpened") == 1;
            }
        }
        return false;
    }

    public void updateFirstTimeOpened(int isFirstTimeOpened) throws SQLException {
        final String sql = "UPDATE onboarding SET isFirstTimeOpened = ?";
        try (PreparedStatement ps = connectionSupplier.get().prepareStatement(sql)) {
            ps.setInt(1, isFirstTimeOpened);
            ps.executeUpdate();
        }
    }

    public static boolean isFirstTimeOpened() {
        try {
            return new OnboardingRepository(() -> DatabaseManager.getInstance().con).readIsFirstTimeOpened();
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, OnboardingRepository.class.getName() + ".isFirstTimeOpened()");
        }
        return false;
    }

    public static void setFirstTimeOpened(int isFirstTimeOpened) {
        try {
            new OnboardingRepository(() -> DatabaseManager.getInstance().con).updateFirstTimeOpened(isFirstTimeOpened);
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, OnboardingRepository.class.getName() + ".setFirstTimeOpened()");
        }
    }
}
