package com.bayoumi.storage.statistics;

import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.KeyValueStore;
import com.bayoumi.util.Logger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Store for application usage statistics
 */
public class StatisticsStore extends KeyValueStore<StatisticsType> {
    private static StatisticsStore instance;
    private static final String TABLE_NAME = "statistics";

    public static synchronized StatisticsStore getInstance() {
        if (instance == null) {
            instance = new StatisticsStore();
        }
        return instance;
    }

    private StatisticsStore() {
        super(TABLE_NAME, StatisticsType.class);
    }

    @Override
    protected List<StatisticsType> getKeysAllowedToHaveEmptyValues() {
        // All statistics values must be numeric, so none are allowed to be empty
        return Collections.emptyList();
    }

    /**
     * Increment the counter for a specific statistic
     */
    public void increment(StatisticsType key) {
        WriteResult result = null;
        try {
            Connection connection = requireConnection();
            synchronized (connection) {
                DatabaseManager.ensureConnectionUsable(connection, "Database");
                int currentValue = Integer.parseInt(getLocked(connection, key, key.getDefaultValue()));
                result = upsertLocked(connection, key, String.valueOf(currentValue + 1));
            }
        } catch (Exception ex) {
            result = new WriteResult("increment", ex);
        }
        if (result != null && result.error != null) {
            handleWriteError(result.op, result.error);
        }
    }

    public Map<String, String> getAllWithPrefix() {
        return super.getAll("statistics.");
    }

    public Map<String, String> getAllWithPrefixOrThrow() throws SQLException {
        return super.getAllOrThrow("statistics.");
    }

    /**
     * Reset all statistics to their default values (0)
     */
    public void resetAll() {
        try {
            Connection connection = requireConnection();
            synchronized (connection) {
                DatabaseManager.ensureConnectionUsable(connection, "Database");
                try (PreparedStatement ps = connection.prepareStatement("UPDATE " + TABLE_NAME + " SET value = 0")) {
                    ps.executeUpdate();
                }
            }
        } catch (Exception ex) {
            Logger.error("Reset failed on " + TABLE_NAME, ex, getClass().getName() + ".resetAll()");
        }
    }
}
