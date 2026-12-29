package com.bayoumi.storage;

import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import io.sentry.Sentry;
import io.sentry.SentryLevel;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Generic key–value store backed by a table of (key TEXT PRIMARY KEY, value TEXT).
 *
 * @param <K> any Enum whose name() is used as the key.
 */
public abstract class KeyValueStore<K extends Enum<K> & KeyValueDefault> {
    private static final AtomicBoolean SQLITE_FULL_REPORTED = new AtomicBoolean(false);
    private final String tableName;
    private final Class<K> keyClass;

    protected KeyValueStore(String tableName, Class<K> keyClass) {
        this.tableName = tableName;
        this.keyClass = keyClass;
        createTableIfNeeded();
    }

    protected Connection requireConnection() throws SQLException {
        Connection connection = DatabaseManager.getInstance().con;
        if (connection == null) {
            throw new SQLException("Database connection is not initialized");
        }
        return connection;
    }

    private void createTableIfNeeded() {
        try {
            Connection connection = requireConnection();
            synchronized (connection) {
                DatabaseManager.ensureConnectionUsable(connection, "Database");
                // 1) ensure the table exists
                try (PreparedStatement ps = connection
                        .prepareStatement("CREATE TABLE IF NOT EXISTS " + tableName + " ( key TEXT PRIMARY KEY, value TEXT );")) {
                    ps.execute();
                }

                // 2) then ensure an index on `key` for faster lookups
                try (PreparedStatement ps = connection
                        .prepareStatement("CREATE INDEX IF NOT EXISTS idx_" + tableName + "_key ON " + tableName + "(key);")) {
                    ps.execute();
                }
            }
        } catch (Exception ex) {
            throw new RuntimeException("Failed to init table or index on " + tableName, ex);
        }
    }

    public void set(K key, String value) {
        try {
            Connection connection = requireConnection();
            synchronized (connection) {
                DatabaseManager.ensureConnectionUsable(connection, "Database");
                if (exists(connection, key)) {
                    Logger.debug("[KeyValueStore] Update >> " + key + ": [" + value + "]");
                    update(connection, key, value);
                } else {
                    Logger.debug("[KeyValueStore] Insert >> " + key + ": [" + value + "]");
                    insert(connection, key, value);
                }
            }
        } catch (Exception ex) {
            handleWriteError("set", ex);
        }
    }

    private boolean exists(Connection connection, K key) {
        final String sql = "SELECT 1 FROM " + tableName + " WHERE key=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key.getName());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (Exception ex) {
            Logger.error("Exists check failed on " + tableName, ex, getClass().getName() + ".exists()");
        }
        return false;
    }

    private void insert(Connection connection, K key, String value) {
        final String sql = "INSERT INTO " + tableName + " (key,value) VALUES(?,?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key.getName());
            ps.setString(2, value);
            ps.executeUpdate();
        } catch (Exception ex) {
            handleWriteError("insert", ex);
        }
    }

    private void update(Connection connection, K key, String value) {
        final String sql = "UPDATE " + tableName + " SET value=? WHERE key=?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, value);
            ps.setString(2, key.getName());
            ps.executeUpdate();
        } catch (Exception ex) {
            handleWriteError("update", ex);
        }
    }

    private void handleWriteError(String op, Exception ex) {
        if (ex.getMessage() != null && ex.getMessage().contains("SQLITE_FULL")) {
            final File dbFile = new File(Constants.assetsPath + "/db/data.db");
            final File parentDir = dbFile.getParentFile();
            final long dbSize = dbFile.exists() ? dbFile.length() : -1L;
            final long usableSpace = parentDir != null ? parentDir.getUsableSpace() : dbFile.getUsableSpace();
            Logger.debug(String.format("[KeyValueStore] SQLITE_FULL on %s.%s (dbSize=%d, usableSpace=%d)",
                    tableName, op, dbSize, usableSpace));
            if (SQLITE_FULL_REPORTED.compareAndSet(false, true)) {
                Sentry.withScope(scope -> {
                    scope.setLevel(SentryLevel.WARNING);
                    scope.setTag("table", tableName);
                    scope.setExtra("db_size_bytes", String.valueOf(dbSize));
                    scope.setExtra("usable_space_bytes", String.valueOf(usableSpace));
                    Sentry.captureMessage("SQLITE_FULL during " + op + " on " + tableName, SentryLevel.WARNING);
                });
            }
            return;
        }
        Logger.error(op + " failed on " + tableName, ex, getClass().getName() + "." + op + "()");
    }

    protected abstract List<K> getKeysAllowedToHaveEmptyValues();

    public String get(K key, String defaultValue) {
        final String sql = "SELECT value FROM " + tableName + " WHERE key=?";
        boolean found = false;
        String value = null;
        try {
            Connection connection = requireConnection();
            synchronized (connection) {
                DatabaseManager.ensureConnectionUsable(connection, "Database");
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, key.getName());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            found = true;
                            value = rs.getString("value");
                        }
                    }
                }

                if (found) {
                    // If the retrieved value is empty, and the key is not allowed to have an empty value,
                    // update the stored value to the default since empty strings are not permitted.
                    if (value != null && value.isEmpty() && !getKeysAllowedToHaveEmptyValues().contains(key)) {
                        update(connection, key, defaultValue);
                        return defaultValue;
                    }

                    // Return the existing value or default if value is null
                    return value != null ? value : defaultValue;
                }

                // not found → insert default
                insert(connection, key, defaultValue);
            }
        } catch (Exception ex) {
            Logger.error("Read error from " + tableName, ex, getClass().getName() + ".get()");
        }

        return defaultValue;
    }

    public Map<K, String> getAllValues() {
        final Map<K, String> map = new EnumMap<>(keyClass);
        final String sql = "SELECT key,value FROM " + tableName;
        try {
            Connection connection = requireConnection();
            synchronized (connection) {
                DatabaseManager.ensureConnectionUsable(connection, "Database");
                try (PreparedStatement ps = connection.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        final String keyName = rs.getString("key");
                        for (K k : keyClass.getEnumConstants()) {
                            if (k.getName().equals(keyName)) {
                                map.put(k, rs.getString("value"));
                                break;
                            }
                        }
                    }
                }
            }
        } catch (Exception ex) {
            Logger.error("getAllValues failed on " + tableName, ex, getClass().getName() + ".getAllValues()");
        }
        return map;
    }

    public Map<String, String> getAll() {
        return getAll("");
    }

    protected Map<String, String> getAll(String keyPrefix) {
        try {
            return getAllOrThrow(keyPrefix);
        } catch (Exception ex) {
            Logger.error("getAll failed on " + tableName, ex, getClass().getName() + ".getAll()");
            return new HashMap<>();
        }
    }

    protected Map<String, String> getAllOrThrow(String keyPrefix) throws SQLException {
        final Map<String, String> map = new HashMap<>();
        final String sql = "SELECT key,value FROM " + tableName;
        Connection connection = requireConnection();
        synchronized (connection) {
            DatabaseManager.ensureConnectionUsable(connection, "Database");
            try (PreparedStatement ps = connection.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(keyPrefix + rs.getString("key"), rs.getString("value"));
                }
            }
        }
        return map;
    }

    public String get(K key) {
        return get(key, key.getDefaultValue());
    }

    public boolean getBoolean(K key) {
        return get(key).equalsIgnoreCase("true");
    }

    public int getInt(K key) {
        return Integer.parseInt(get(key));
    }

    public double getDouble(K key) {
        return Double.parseDouble(get(key));
    }
}
